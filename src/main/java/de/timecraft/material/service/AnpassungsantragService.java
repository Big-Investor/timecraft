package de.timecraft.material.service;

import de.timecraft.antraege.model.Antragsstatus;
import de.timecraft.benutzer.api.Rolle;
import de.timecraft.geruest.common.FachlicheException;
import de.timecraft.geruest.common.NichtGefundenException;
import de.timecraft.geruest.common.ZugriffVerweigertException;
import de.timecraft.material.api.MaterialantragInfo;
import de.timecraft.material.api.MaterialantragPruefung;
import de.timecraft.material.model.Materialanpassungsantrag;
import de.timecraft.material.model.Materialposition;
import de.timecraft.material.model.Materialprotokoll;
import de.timecraft.material.model.Protokollaktion;
import de.timecraft.material.repository.AnpassungsantragRepository;
import de.timecraft.material.repository.MaterialpositionRepository;
import de.timecraft.material.repository.MaterialprotokollRepository;
import de.timecraft.projekte.api.ProjektInfo;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Mehrbedarf (Material-Anpassungsantrag) einreichen, zurueckziehen und entscheiden (FA-M4-04 bis FA-M4-06).
 * Stellt die verantwortliche Projektleitung selbst den Antrag, ist er sofort genehmigt: So hat jede
 * Mengenaenderung einen Antrag mit Begruendung.
 *
 * @author Tharsan Arumuganathar
 */
@Service
public class AnpassungsantragService implements MaterialantragPruefung {

    /** Spalte begruendung hat 255 Zeichen; davon braucht der laengste Grund "Kundenänderung: " 16. */
    public static final int MAX_FREITEXT = 239;
    /** Spalte entscheidungshinweis. */
    public static final int MAX_KOMMENTAR = 255;

    private final AnpassungsantragRepository antragRepository;
    private final MaterialpositionRepository positionRepository;
    private final MaterialprotokollRepository protokollRepository;
    private final ProjektZugriff projektZugriff;
    private final Personennamen personennamen;
    private final Clock clock;

    /**
     * @param antragRepository Antraege
     * @param positionRepository Materialpositionen
     * @param protokollRepository Materialprotokoll
     * @param projektZugriff Projekte und projektbezogene Rechte
     * @param personennamen Namen zu Mitarbeiter-IDs
     * @param clock Uhr (Europe/Berlin)
     */
    public AnpassungsantragService(AnpassungsantragRepository antragRepository,
            MaterialpositionRepository positionRepository, MaterialprotokollRepository protokollRepository,
            ProjektZugriff projektZugriff, Personennamen personennamen, Clock clock) {
        this.antragRepository = antragRepository;
        this.positionRepository = positionRepository;
        this.protokollRepository = protokollRepository;
        this.projektZugriff = projektZugriff;
        this.personennamen = personennamen;
        this.clock = clock;
    }

    /**
     * Geplante Materialien des Projekts ohne Preise, als Auswahl fuer den Mehrbedarf.
     *
     * @param mitarbeiterId angemeldete Person
     * @param rolle Rolle der angemeldeten Person, null heisst nicht angemeldet
     * @param projektId Projekt
     * @return Positionen mit Bezeichnung, Einheit und Soll-Menge
     */
    @Transactional(readOnly = true)
    public List<PlanungOhnePreis> geplanteMaterialien(long mitarbeiterId, Rolle rolle, long projektId) {
        projektZugriff.pruefeTeilnahme(mitarbeiterId, rolle, projektId);
        return positionRepository.findByProjektIdOrderByIdAsc(projektId).stream()
                .map(p -> new PlanungOhnePreis(p.getId(), p.getMaterial().getBezeichnung(),
                        p.getMaterial().getEinheit(), p.getSollMenge()))
                .toList();
    }

    /**
     * Stellt einen Mehrbedarf (Status OFFEN). Stellt ihn die verantwortliche Projektleitung selbst,
     * ist er sofort genehmigt.
     *
     * @param mitarbeiterId angemeldete Person
     * @param rolle Rolle der angemeldeten Person, null heisst nicht angemeldet
     * @param positionId Materialposition
     * @param zusatzmenge zusaetzliche Menge, groesser als 0
     * @param grund gewaehlter Grund, darf leer sein
     * @param text Pflichtbegruendung
     * @return gespeicherter Antrag
     */
    @Transactional
    public Materialanpassungsantrag einreichen(long mitarbeiterId, Rolle rolle, long positionId,
            BigDecimal zusatzmenge, Mehrbedarfsgrund grund, String text) {
        Rechte.pruefeAngemeldet(rolle);
        Materialposition position = position(positionId);
        ProjektInfo projekt = projektZugriff.pruefeTeilnahme(mitarbeiterId, rolle, position.getProjektId());
        ProjektZugriff.pruefeAktiv(projekt);
        BigDecimal zusatz = Betraege.pruefeMenge(zusatzmenge, "die zusätzliche Menge");
        String begruendung = begruendung(grund, text);
        Instant jetzt = clock.instant();
        Materialanpassungsantrag antrag = new Materialanpassungsantrag(position, zusatz);
        antrag.setAntragstellerId(mitarbeiterId);
        antrag.setEingereichtAm(jetzt);
        antrag.setBegruendung(begruendung);
        if (ProjektZugriff.istVerantwortlich(mitarbeiterId, rolle, projekt)) {
            genehmigen(antrag, mitarbeiterId, jetzt);
        }
        return antragRepository.save(antrag);
    }

    /**
     * Zieht einen eigenen offenen Antrag zurueck.
     *
     * @param mitarbeiterId angemeldete Person
     * @param rolle Rolle der angemeldeten Person, null heisst nicht angemeldet
     * @param antragId Antrag
     */
    @Transactional
    public void zurueckziehen(long mitarbeiterId, Rolle rolle, long antragId) {
        Rechte.pruefeAngemeldet(rolle);
        Materialanpassungsantrag antrag = gesperrt(antragId);
        if (antrag.getAntragstellerId() != mitarbeiterId) {
            throw new ZugriffVerweigertException("Sie können nur Ihre eigenen Anträge zurückziehen.");
        }
        pruefeOffen(antrag);
        antrag.setStatus(Antragsstatus.ZURUECKGEZOGEN);
    }

    /**
     * Offene Antraege eines Projekts fuer die verantwortliche Projektleitung (Geschaeftsfuehrung und Admin duerfen lesen).
     *
     * @param mitarbeiterId angemeldete Person
     * @param rolle Rolle der angemeldeten Person, null heisst nicht angemeldet
     * @param projektId Projekt
     * @return offene Antraege mit Alt-/Neuwert und Kostendifferenz, aelteste zuerst
     */
    @Transactional(readOnly = true)
    public List<AntragZurPruefung> offeneAntraege(long mitarbeiterId, Rolle rolle, long projektId) {
        projektZugriff.pruefeKostensicht(mitarbeiterId, rolle, projektId);
        return antragRepository.findByMaterialpositionProjektIdAndStatusOrderByEingereichtAmAsc(projektId,
                Antragsstatus.OFFEN).stream()
                .map(a -> AntragZurPruefung.aus(a, personennamen.name(a.getAntragstellerId()))).toList();
    }

    /**
     * Für die gemeinsame Seite "Anträge prüfen" (M5): alle Anträge der Projekte, für die die Person
     * entscheiden darf (verantwortete Projekte der Projektleitung), neueste zuerst. Für die
     * Geschäftsführung leer: Sie nutzt die Seite für andere Anträge, entscheidet aber keinen Mehrbedarf.
     *
     * @author Alper Sayar
     */
    @Override
    @Transactional(readOnly = true)
    public List<MaterialantragInfo> antraegeZurPruefung(long mitarbeiterId, Rolle rolle) {
        Rechte.pruefeAngemeldet(rolle);
        if (!rolle.istLeitung()) {
            throw new ZugriffVerweigertException("Das darf nur die verantwortliche Projektleitung.");
        }
        if (rolle == Rolle.GF) {
            return List.of();
        }
        // Nur die Projekte, die diese Projektleitung verantwortet; die Namen braucht die Prüfansicht.
        Map<Long, String> projektnamen = new LinkedHashMap<>();
        for (ProjektInfo projekt : projektZugriff.projekteMitKostensicht(mitarbeiterId, rolle)) {
            projektnamen.put(projekt.projektId(), projekt.name());
        }
        if (projektnamen.isEmpty()) {
            return List.of();
        }
        List<Materialanpassungsantrag> antraege = antragRepository
                .findByMaterialpositionProjektIdInOrderByEingereichtAmDesc(projektnamen.keySet());
        return antraege.stream()
                .map(a -> zurPruefung(a, projektnamen.get(a.getMaterialposition().getProjektId()), antraege))
                .toList();
    }

    /**
     * Die Soll-Menge ändert sich nur durch Genehmigungen ({@code erhoeheSollMenge}). Deshalb ergibt sich der
     * Stand zu einem Antrag aus der heutigen Soll-Menge minus aller später genehmigten Zusatzmengen derselben
     * Position. Offene Anträge zeigen den heutigen Stand, auf dem die Freigabe aufsetzt.
     *
     * @author Alper Sayar
     */
    private static MaterialantragInfo zurPruefung(Materialanpassungsantrag antrag, String projektname,
            List<Materialanpassungsantrag> alleAntraege) {
        Materialposition position = antrag.getMaterialposition();
        BigDecimal zusatz = antrag.getZusatzmenge();
        BigDecimal alt = position.getSollMenge();
        // Bei entschiedenen Anträgen die Mengen abziehen, die danach auf derselben Position genehmigt wurden.
        if (antrag.getStatus() != Antragsstatus.OFFEN) {
            for (Materialanpassungsantrag anderer : alleAntraege) {
                if (anderer.getMaterialposition().getId().equals(position.getId())
                        && anderer.getStatus() == Antragsstatus.GENEHMIGT && spaeterGenehmigt(anderer, antrag)) {
                    alt = alt.subtract(anderer.getZusatzmenge());
                }
            }
        }
        // Ein genehmigter Antrag steckt selbst schon in der Soll-Menge.
        if (antrag.getStatus() == Antragsstatus.GENEHMIGT) {
            alt = alt.subtract(zusatz);
        }
        return new MaterialantragInfo(antrag.getId(), antrag.getAntragstellerId(), position.getProjektId(),
                projektname, position.getMaterial().getBezeichnung(), position.getMaterial().getEinheit().kuerzel(),
                alt, zusatz, alt.add(zusatz),
                Betraege.runden(zusatz.multiply(position.getMaterial().getEinkaufspreis())),
                antrag.getBegruendung(), antrag.getStatus(), antrag.getEingereichtAm(), antrag.getEntscheiderId(),
                antrag.getEntschiedenAm(), antrag.getEntscheidungshinweis());
    }

    /**
     * Wurde {@code genehmigt} nach dem Bezugszeitpunkt von {@code antrag} genehmigt (Entscheidung, sonst
     * Einreichung, weil das Zurückziehen keinen Zeitpunkt speichert: zurückgezogene Anträge zeigen den Stand
     * bei der Einreichung)? Bei gleichem Zeitpunkt entscheidet die Reihenfolge der IDs.
     *
     * @author Alper Sayar
     */
    private static boolean spaeterGenehmigt(Materialanpassungsantrag genehmigt, Materialanpassungsantrag antrag) {
        if (genehmigt.getId().equals(antrag.getId())) {
            return false;
        }
        Instant bezug = antrag.getEntschiedenAm() != null ? antrag.getEntschiedenAm() : antrag.getEingereichtAm();
        return genehmigt.getEntschiedenAm().isAfter(bezug)
                || genehmigt.getEntschiedenAm().equals(bezug) && genehmigt.getId() > antrag.getId();
    }

    /**
     * Eigene Antraege, neueste zuerst.
     *
     * @param mitarbeiterId angemeldete Person
     * @param rolle Rolle der angemeldeten Person, null heisst nicht angemeldet
     * @return eigene Antraege ohne Preise, neueste zuerst
     */
    @Transactional(readOnly = true)
    public List<MeinMehrbedarf> meineAntraege(long mitarbeiterId, Rolle rolle) {
        Rechte.pruefeAngemeldet(rolle);
        return antragRepository.findByAntragstellerIdOrderByEingereichtAmDescIdDesc(mitarbeiterId).stream()
                .map(a -> MeinMehrbedarf.aus(a, projektZugriff.projektname(a.getMaterialposition().getProjektId()),
                        personennamen.name(a.getEntscheiderId())))
                .toList();
    }

    /**
     * Aktive Projekte zur Auswahl beim Mehrbedarf, ohne Preise.
     *
     * @param mitarbeiterId angemeldete Person
     * @param rolle Rolle der angemeldeten Person, null heisst nicht angemeldet
     * @return aktive Projekte, fuer die die Person Mehrbedarf stellen darf, ohne Preise
     */
    @Transactional(readOnly = true)
    public List<Projektauswahl> projekteFuerMehrbedarf(long mitarbeiterId, Rolle rolle) {
        return projektZugriff.projekteFuerMehrbedarf(mitarbeiterId, rolle).stream()
                .map(p -> new Projektauswahl(p.projektId(), p.name())).toList();
    }

    /**
     * Projekthistorie Material (FA-M4-06): eingeplante Positionen und genehmigte Mehrbedarfe.
     *
     * @param mitarbeiterId angemeldete Person
     * @param rolle Rolle der angemeldeten Person, null heisst nicht angemeldet
     * @param projektId Projekt
     * @return Eintraege, neueste zuerst
     */
    @Transactional(readOnly = true)
    public List<HistorienEintrag> projekthistorie(long mitarbeiterId, Rolle rolle, long projektId) {
        projektZugriff.pruefeKostensicht(mitarbeiterId, rolle, projektId);
        List<HistorienEintrag> eintraege = new ArrayList<>(eingeplant(projektId));
        for (Materialanpassungsantrag antrag : antragRepository
                .findByMaterialpositionProjektIdAndStatusOrderByEingereichtAmAsc(projektId, Antragsstatus.GENEHMIGT)) {
            Materialposition position = antrag.getMaterialposition();
            eintraege.add(new HistorienEintrag(LocalDateTime.ofInstant(antrag.getEntschiedenAm(), clock.getZone()),
                    HistorienEintrag.Art.GENEHMIGT, 1, position.getMaterial().getBezeichnung(),
                    position.getMaterial().getEinheit(), antrag.getZusatzmenge(), antrag.getBegruendung(),
                    personennamen.name(antrag.getEntscheiderId())));
        }
        eintraege.sort(Comparator.comparing(HistorienEintrag::zeitpunkt).reversed());
        return eintraege;
    }

    /**
     * Eingeplante Positionen wie im Mockup zusammengefasst: je Tag und Person ein Eintrag. Der erste Eintrag
     * des Projekts heisst ANGELEGT ("Materialplanung angelegt (5 Positionen)"), spaetere EINGEPLANT.
     */
    private List<HistorienEintrag> eingeplant(long projektId) {
        Map<String, List<Materialprotokoll>> gruppen = new LinkedHashMap<>();
        for (Materialprotokoll protokoll : protokollRepository.findByMaterialpositionProjektIdOrderByZeitpunktAscIdAsc(projektId)) {
            if (protokoll.getAktion() == Protokollaktion.GEBUCHT) {
                String tagUndPerson = protokoll.getZeitpunkt().toLocalDate() + "/" + protokoll.getGeaendertVonId();
                gruppen.computeIfAbsent(tagUndPerson, neu -> new ArrayList<>()).add(protokoll);
            }
        }
        List<HistorienEintrag> eintraege = new ArrayList<>();
        for (List<Materialprotokoll> gruppe : gruppen.values()) {
            Materialprotokoll erster = gruppe.get(0);
            Materialposition position = erster.getMaterialposition();
            HistorienEintrag.Art art = eintraege.isEmpty() ? HistorienEintrag.Art.ANGELEGT : HistorienEintrag.Art.EINGEPLANT;
            eintraege.add(new HistorienEintrag(erster.getZeitpunkt(), art, gruppe.size(),
                    position.getMaterial().getBezeichnung(), position.getMaterial().getEinheit(), erster.getNeuerWert(),
                    null, personennamen.name(erster.getGeaendertVonId())));
        }
        return eintraege;
    }

    /**
     * Freigabe: Soll-Menge erhoehen, Antrag GENEHMIGT, Protokoll GENEHMIGT, alles in einer Transaktion.
     *
     * @param mitarbeiterId angemeldete Person (verantwortliche Projektleitung)
     * @param rolle Rolle der angemeldeten Person, null heisst nicht angemeldet
     * @param antragId offener Antrag
     */
    @Transactional
    @Override
    public void freigeben(long mitarbeiterId, Rolle rolle, long antragId) {
        Rechte.pruefeAngemeldet(rolle);
        Materialanpassungsantrag antrag = gesperrt(antragId);
        ProjektInfo projekt = projektZugriff.pruefeVerantwortlich(mitarbeiterId, rolle,
                antrag.getMaterialposition().getProjektId());
        pruefeOffen(antrag);
        ProjektZugriff.pruefeAktiv(projekt);
        genehmigen(antrag, mitarbeiterId, clock.instant());
    }

    /**
     * Ablehnung mit Pflichtkommentar; Mengen bleiben unveraendert.
     *
     * @param mitarbeiterId angemeldete Person (verantwortliche Projektleitung)
     * @param rolle Rolle der angemeldeten Person, null heisst nicht angemeldet
     * @param antragId offener Antrag
     * @param kommentar Pflichtbegruendung der Ablehnung
     */
    @Transactional
    @Override
    public void ablehnen(long mitarbeiterId, Rolle rolle, long antragId, String kommentar) {
        Rechte.pruefeAngemeldet(rolle);
        Materialanpassungsantrag antrag = gesperrt(antragId);
        projektZugriff.pruefeVerantwortlich(mitarbeiterId, rolle, antrag.getMaterialposition().getProjektId());
        pruefeOffen(antrag);
        String hinweis = pflichttext(kommentar, "Bitte begründen Sie die Ablehnung.", MAX_KOMMENTAR);
        antrag.setStatus(Antragsstatus.ABGELEHNT);
        antrag.setEntscheiderId(mitarbeiterId);
        antrag.setEntschiedenAm(clock.instant());
        antrag.setEntscheidungshinweis(hinweis);
    }

    private void genehmigen(Materialanpassungsantrag antrag, long entscheiderId, Instant jetzt) {
        Materialposition position = antrag.getMaterialposition();
        BigDecimal alt = position.getSollMenge();
        BigDecimal neu = alt.add(antrag.getZusatzmenge());
        if (neu.compareTo(Betraege.HOECHSTWERT) > 0) {
            throw new FachlicheException("Die neue Soll-Menge wäre zu groß. Bitte prüfen Sie die Menge.");
        }
        position.erhoeheSollMenge(antrag.getZusatzmenge());
        antrag.setStatus(Antragsstatus.GENEHMIGT);
        antrag.setEntscheiderId(entscheiderId);
        antrag.setEntschiedenAm(jetzt);
        protokollRepository.save(new Materialprotokoll(position, entscheiderId,
                LocalDateTime.ofInstant(jetzt, clock.getZone()), Protokollaktion.GENEHMIGT, alt, neu));
    }

    private Materialposition position(long positionId) {
        return positionRepository.findById(positionId)
                .orElseThrow(() -> new NichtGefundenException("Die Materialposition wurde nicht gefunden."));
    }

    private Materialanpassungsantrag gesperrt(long antragId) {
        return antragRepository.findeGesperrt(antragId)
                .orElseThrow(() -> new NichtGefundenException("Der Antrag wurde nicht gefunden."));
    }

    private static void pruefeOffen(Materialanpassungsantrag antrag) {
        if (antrag.getStatus() != Antragsstatus.OFFEN) {
            throw new FachlicheException("Der Antrag ist nicht mehr offen. Er wurde inzwischen entschieden oder zurückgezogen.");
        }
    }

    private static String begruendung(Mehrbedarfsgrund grund, String text) {
        String freitext = pflichttext(text, "Bitte begründen Sie den Mehrbedarf.", MAX_FREITEXT);
        return grund == null ? freitext : grund.text() + ": " + freitext;
    }

    private static String pflichttext(String text, String meldungWennLeer, int maxLaenge) {
        if (text == null || text.isBlank()) {
            throw new FachlicheException(meldungWennLeer);
        }
        String bereinigt = text.strip();
        if (bereinigt.length() > maxLaenge) {
            throw new FachlicheException("Bitte fassen Sie sich kürzer (höchstens " + maxLaenge + " Zeichen).");
        }
        return bereinigt;
    }
}
