package de.timecraft.antraege.service;

import de.timecraft.antraege.model.Abwesenheitsantrag;
import de.timecraft.antraege.model.Antrag;
import de.timecraft.antraege.model.Antragsstatus;
import de.timecraft.antraege.model.Antragstyp;
import de.timecraft.antraege.model.Stornoantrag;
import de.timecraft.antraege.model.Urlaubsart;
import de.timecraft.antraege.model.Zeitkorrekturantrag;
import de.timecraft.antraege.repository.AntragRepository;
import de.timecraft.benutzer.api.MitarbeiterAuskunft;
import de.timecraft.benutzer.api.MitarbeiterInfo;
import de.timecraft.benutzer.api.Rolle;
import de.timecraft.geruest.common.FachlicheException;
import de.timecraft.geruest.common.NichtGefundenException;
import de.timecraft.geruest.common.ZugriffVerweigertException;
import de.timecraft.projekte.api.ProjektAuskunft;
import de.timecraft.material.api.MaterialantragInfo;
import de.timecraft.material.api.MaterialantragPruefung;
import de.timecraft.projekte.api.ProjektInfo;
import de.timecraft.zeiterfassung.api.AbwesenheitsUebernahme;
import de.timecraft.zeiterfassung.api.BuchungInfo;
import de.timecraft.zeiterfassung.api.BuchungsAuskunft;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Anträge stellen, ansehen, bearbeiten und zurückziehen (FA-M5-01 bis FA-M5-11, FA-M5-19).
 * <p>
 * Die View übergibt die angemeldete Person ({@code mitarbeiterId}, {@code rolle}); jede öffentliche
 * Methode prüft zuerst die Rolle und dann über den {@link AntragRegelnService} die Fachregeln. Erst wenn
 * alles stimmt, wird gespeichert. Bearbeiten und Zurückziehen sperren die Zeile, damit nicht gleichzeitig
 * eine Entscheidung den Antrag ändert.
 * <p>
 * Für die Projektleitung liefert der Service die Liste der zuständigen Anträge. Die Seite „Anträge prüfen“
 * zeigt zusätzlich die Materialanpassungsanträge aus M4, die über die Schnittstelle
 * {@code MaterialantragPruefung} kommen. Anträge der Geschäftsführung werden sofort genehmigt, weil es
 * keine übergeordnete Stelle gibt.
 *
 * @author Alper Sayar
 */
@Service
public class AntragService {

    private final AntragRepository repository;
    private final AntragRegelnService regeln;
    private final MitarbeiterAuskunft mitarbeiterAuskunft;
    private final BuchungsAuskunft buchungsAuskunft;
    private final AbwesenheitsUebernahme abwesenheitsUebernahme;
    private final ProjektAuskunft projektAuskunft;
    private final Clock clock;
    private final EntscheidungService entscheidung;
    private final MaterialantragPruefung materialantraege;

    /** "@Lazy": Spring holt die Schnittstellen von M2 und M4 erst beim ersten Aufruf (wie M3 und M6). */
    public AntragService(AntragRepository repository, AntragRegelnService regeln,
            MitarbeiterAuskunft mitarbeiterAuskunft, @Lazy BuchungsAuskunft buchungsAuskunft,
            @Lazy AbwesenheitsUebernahme abwesenheitsUebernahme, ProjektAuskunft projektAuskunft, Clock clock,
            EntscheidungService entscheidung, @Lazy MaterialantragPruefung materialantraege) {
        this.repository = repository;
        this.regeln = regeln;
        this.mitarbeiterAuskunft = mitarbeiterAuskunft;
        this.buchungsAuskunft = buchungsAuskunft;
        this.abwesenheitsUebernahme = abwesenheitsUebernahme;
        this.projektAuskunft = projektAuskunft;
        this.clock = clock;
        this.entscheidung = entscheidung;
        this.materialantraege = materialantraege;
    }

    // ---------- Erstellen (UC-M5-02) ----------

    /**
     * Stellt einen Antrag auf Urlaub, Krankheit oder sonstige Abwesenheit (UC-M5-02).
     * <p>
     * Der Antrag startet mit Status OFFEN und dem Zeitpunkt der Einreichung. Ist eine Regel verletzt, kommt
     * eine Fachausnahme und nichts wird gespeichert. Stellt die Geschäftsführung den Antrag, ist er sofort
     * genehmigt, weil es keine übergeordnete Stelle gibt.
     */
    @Transactional
    public Abwesenheitsantrag abwesenheitBeantragen(long mitarbeiterId, Rolle rolle, AbwesenheitsDaten daten) {
        AntragRechte.pruefeAntragsteller(rolle);
        return eingereicht(rolle, neueAbwesenheit(mitarbeiterId, daten, null));
    }

    /**
     * Stellt einen Antrag auf Korrektur einer eigenen, abgeschlossenen Buchung (FA-M5-03, US-M5-04).
     * <p>
     * Die alten Werte liest das System selbst aus M2 und speichert sie im Antrag. Die Buchung selbst ändert
     * sich erst mit der Genehmigung.
     */
    @Transactional
    public Zeitkorrekturantrag zeitkorrekturBeantragen(long mitarbeiterId, Rolle rolle, ZeitkorrekturDaten daten) {
        AntragRechte.pruefeAntragsteller(rolle);
        return eingereicht(rolle, neueZeitkorrektur(mitarbeiterId, daten, null));
    }

    // ---------- Änderung und Storno genehmigter Anträge (UC-M5-10, FA-M5-15) ----------

    /**
     * Ändert eine genehmigte Abwesenheit über einen neuen, verknüpften Antrag (FA-M5-15, US-M5-08).
     * <p>
     * Der ursprüngliche Antrag bleibt unverändert GENEHMIGT. Erst wenn die Änderung genehmigt ist, ersetzt
     * M2 die alte Abwesenheit durch die neue.
     */
    @Transactional
    public Abwesenheitsantrag abwesenheitAendern(long mitarbeiterId, Rolle rolle, Long bezugsantragId,
            AbwesenheitsDaten daten) {
        AntragRechte.pruefeAntragsteller(rolle);
        return eingereicht(rolle, neueAbwesenheit(mitarbeiterId, daten, bezugsantragId));
    }

    /**
     * Ändert eine genehmigte Zeitkorrektur über einen neuen, verknüpften Antrag für dieselbe Buchung.
     * <p>
     * Als alte Werte gilt der heutige Stand der Buchung in M2, also schon mit der ersten Korrektur.
     */
    @Transactional
    public Zeitkorrekturantrag zeitkorrekturAendern(long mitarbeiterId, Rolle rolle, Long bezugsantragId,
            ZeitkorrekturDaten daten) {
        AntragRechte.pruefeAntragsteller(rolle);
        return eingereicht(rolle, neueZeitkorrektur(mitarbeiterId, daten, bezugsantragId));
    }

    /**
     * Beantragt das Storno einer genehmigten Abwesenheit (FA-M5-15); der Grund ist Pflicht.
     * <p>
     * Die Abwesenheit bleibt bestehen, bis das Storno genehmigt ist.
     */
    @Transactional
    public Stornoantrag stornoBeantragen(long mitarbeiterId, Rolle rolle, Long bezugsantragId, String grund) {
        AntragRechte.pruefeAntragsteller(rolle);
        Stornoantrag antrag = new Stornoantrag();
        antrag.setAntragstellerId(mitarbeiterId);
        antrag.setEingereichtAm(clock.instant());
        antrag.setBezugsantragId(bezugsantragId);
        antrag.setBegruendung(bereinigt(grund));
        regeln.pruefe(antrag);
        return eingereicht(rolle, repository.save(antrag));
    }

    /** Eigene genehmigte Anträge, die noch geändert oder storniert werden können (Auswahl im Formular). */
    @Transactional(readOnly = true)
    public List<AntragAnsicht> aenderbareAntraege(long mitarbeiterId, Rolle rolle) {
        AntragRechte.pruefeAntragsteller(rolle);
        return repository.findByAntragstellerIdOrderByEingereichtAmDesc(mitarbeiterId).stream()
                .filter(antrag -> antrag.getStatus() == Antragsstatus.GENEHMIGT)
                .filter(antrag -> antrag instanceof Abwesenheitsantrag || antrag instanceof Zeitkorrekturantrag)
                .filter(antrag -> repository.findByBezugsantragId(antrag.getId()).stream()
                        .noneMatch(folge -> folge.getStatus() == Antragsstatus.OFFEN
                                || folge.getStatus() == Antragsstatus.GENEHMIGT))
                .map(antrag -> ansicht(antrag, false))
                .toList();
    }

    // ---------- Bearbeiten und Zurückziehen (UC-M5-05, UC-M5-06) ----------

    /** Ändert einen eigenen offenen Abwesenheitsantrag; die Regeln werden mit den neuen Werten vollständig geprüft. */
    @Transactional
    public Abwesenheitsantrag abwesenheitBearbeiten(long mitarbeiterId, Rolle rolle, long antragId,
            AbwesenheitsDaten daten) {
        AntragRechte.pruefeAntragsteller(rolle);
        if (!(eigenerOffenerAntrag(mitarbeiterId, antragId) instanceof Abwesenheitsantrag antrag)) {
            throw new FachlicheException("Dieser Antrag ist keine Abwesenheit.");
        }
        uebernehmen(antrag, daten);
        regeln.pruefe(antrag);
        return antrag;
    }

    /** Ändert die Wunschwerte einer eigenen offenen Zeitkorrektur. Die betroffene Buchung bleibt dieselbe. */
    @Transactional
    public Zeitkorrekturantrag zeitkorrekturBearbeiten(long mitarbeiterId, Rolle rolle, long antragId,
            ZeitkorrekturDaten daten) {
        AntragRechte.pruefeAntragsteller(rolle);
        if (!(eigenerOffenerAntrag(mitarbeiterId, antragId) instanceof Zeitkorrekturantrag antrag)) {
            throw new FachlicheException("Dieser Antrag ist keine Zeitkorrektur.");
        }
        if (!Objects.equals(daten.zeiteintragId(), antrag.getZeiteintragId())) {
            throw new FachlicheException("Die Buchung eines Antrags kann nicht gewechselt werden. "
                    + "Bitte stellen Sie dafür einen neuen Antrag.");
        }
        uebernehmen(antrag, daten);
        regeln.pruefe(antrag);
        return antrag;
    }

    /** Bei einem offenen Storno lässt sich nur der Grund ändern. */
    @Transactional
    public Stornoantrag stornoBearbeiten(long mitarbeiterId, Rolle rolle, long antragId, String grund) {
        AntragRechte.pruefeAntragsteller(rolle);
        if (!(eigenerOffenerAntrag(mitarbeiterId, antragId) instanceof Stornoantrag antrag)) {
            throw new FachlicheException("Dieser Antrag ist kein Storno.");
        }
        antrag.setBegruendung(bereinigt(grund));
        regeln.pruefe(antrag);
        return antrag;
    }

    /**
     * Zieht einen eigenen offenen Antrag zurück (UC-M5-06, US-M5-07).
     * <p>
     * Der Antrag wird nicht gelöscht, sondern bleibt mit Status ZURUECKGEZOGEN erhalten. Fachdaten ändern
     * sich nicht, weil ein offener Antrag noch keine geändert hat.
     */
    @Transactional
    public void zurueckziehen(long mitarbeiterId, Rolle rolle, long antragId) {
        AntragRechte.pruefeAntragsteller(rolle);
        eigenerOffenerAntrag(mitarbeiterId, antragId).setStatus(Antragsstatus.ZURUECKGEZOGEN);
    }

    // ---------- Ansehen (UC-M5-01, UC-M5-07, UC-M5-11) ----------

    /** Eigene Anträge mit Status, Entscheidung und Hinweis, neueste zuerst (FA-M5-08, FA-M5-18). */
    @Transactional(readOnly = true)
    public List<AntragAnsicht> eigeneAntraege(long mitarbeiterId, Rolle rolle) {
        AntragRechte.pruefeAntragsteller(rolle);
        return repository.findByAntragstellerIdOrderByEingereichtAmDesc(mitarbeiterId).stream()
                .filter(antrag -> Antragstyp.von(antrag) != null)
                .map(antrag -> ansicht(antrag, false))
                .toList();
    }

    /**
     * Anträge aller Personen, deren Vorgesetzte die angemeldete Person ist, gefiltert und neueste zuerst
     * (FA-M5-10, US-M5-05).
     * <p>
     * Nur Projektleitung und Geschäftsführung dürfen die Liste sehen, und jede sieht nur die Anträge ihres
     * eigenen Teams.
     */
    @Transactional(readOnly = true)
    public List<AntragAnsicht> zustaendigeAntraege(long projektleitungId, Rolle rolle, AntragFilter filter) {
        AntragRechte.pruefeProjektleitung(rolle);
        List<Long> team = teamVon(projektleitungId).stream().map(MitarbeiterInfo::mitarbeiterId).toList();
        if (team.isEmpty()) {
            return List.of();
        }
        return repository.findByAntragstellerIdInOrderByEingereichtAmDesc(team).stream()
                .filter(antrag -> Antragstyp.von(antrag) != null && passt(antrag, filter))
                .map(antrag -> ansicht(antrag, true))
                .toList();
    }

    /**
     * Ein einzelner Antrag mit allen Prüfdaten (FA-M5-11).
     * <p>
     * Sehen dürfen ihn nur die Person, die ihn gestellt hat, und die zuständige Leitung (FA-M5-19). Alle
     * anderen bekommen „Zugriff verweigert“, auch wenn sie die ID kennen.
     */
    @Transactional(readOnly = true)
    public AntragAnsicht antrag(long mitarbeiterId, Rolle rolle, long antragId) {
        AntragRechte.pruefeAntragsteller(rolle);
        Antrag antrag = repository.findById(antragId)
                .filter(gefunden -> Antragstyp.von(gefunden) != null)
                .orElseThrow(() -> new NichtGefundenException("Der Antrag wurde nicht gefunden."));
        if (antrag.getAntragstellerId() == mitarbeiterId) {
            return ansicht(antrag, false);
        }
        if (rolle.istLeitung() && regeln.istZustaendig(mitarbeiterId, antrag.getAntragstellerId())) {
            return ansicht(antrag, true);
        }
        throw new ZugriffVerweigertException("Sie haben keinen Zugriff auf diesen Antrag.");
    }

    // ---------- Auswahllisten für das Formular ----------

    /**
     * Gemeinsame Liste der Seite "Anträge prüfen": die zuständigen M5-Anträge und die Materialanträge
     * aus M4, für die die Person entscheiden darf (verantwortete Projekte, Regel von M4), neueste zuerst.
     * Bei Materialanträgen filtert der Zeitraum nach dem Tag der Einreichung.
     */
    @Transactional(readOnly = true)
    public List<Pruefeintrag> pruefliste(long projektleitungId, Rolle rolle, AntragFilter filter) {
        AntragRechte.pruefeProjektleitung(rolle);
        List<Pruefeintrag> eintraege = new ArrayList<>();
        for (AntragAnsicht ansicht : zustaendigeAntraege(projektleitungId, rolle, filter)) {
            eintraege.add(new Pruefeintrag(ansicht, null, ansicht.antragstellerName(), ansicht.entscheiderName()));
        }
        // Materialanträge kommen über die Schnittstelle von M4; welche die Person entscheiden darf, regelt M4.
        for (MaterialantragInfo material : materialantraege.antraegeZurPruefung(projektleitungId, rolle)) {
            if (passt(material, filter)) {
                eintraege.add(new Pruefeintrag(null, material, name(material.antragstellerId()),
                        material.entscheiderId() == null ? null : name(material.entscheiderId())));
            }
        }
        // Beide Arten gemischt, die neuesten zuerst.
        eintraege.sort(Comparator.comparing(Pruefeintrag::eingereichtAm).reversed());
        return eintraege;
    }

    /**
     * Personen für den Filter "Mitarbeiter": das Team der Projektleitung und die Antragsteller der
     * Materialanträge, die sie prüfen darf, nach Namen sortiert.
     */
    public List<MitarbeiterInfo> zugeordneteMitarbeiter(long projektleitungId, Rolle rolle) {
        AntragRechte.pruefeProjektleitung(rolle);
        Map<Long, MitarbeiterInfo> personen = new LinkedHashMap<>();
        teamVon(projektleitungId).forEach(person -> personen.put(person.mitarbeiterId(), person));
        for (MaterialantragInfo material : materialantraege.antraegeZurPruefung(projektleitungId, rolle)) {
            mitarbeiterAuskunft.finde(material.antragstellerId())
                    .ifPresent(person -> personen.putIfAbsent(person.mitarbeiterId(), person));
        }
        return personen.values().stream()
                .sorted(Comparator.comparing(MitarbeiterInfo::nachname).thenComparing(MitarbeiterInfo::vorname))
                .toList();
    }

    /** Eigene abgeschlossene Buchungen, die den Tag berühren (Auswahl für die Zeitkorrektur). */
    public List<BuchungInfo> buchungenAmTag(long mitarbeiterId, Rolle rolle, LocalDate tag) {
        AntragRechte.pruefeAntragsteller(rolle);
        if (tag == null) {
            return List.of();
        }
        return buchungsAuskunft.buchungen(mitarbeiterId, tag.atStartOfDay(clock.getZone()).toInstant(),
                tag.plusDays(1).atStartOfDay(clock.getZone()).toInstant()).stream()
                .filter(buchung -> buchung.mitarbeiterId() == mitarbeiterId && !buchung.laeuft())
                .sorted(Comparator.comparing(BuchungInfo::beginn))
                .toList();
    }

    /**
     * Projekte für die Auswahl einer Zeitkorrektur: die aktiven Projekte der Person und das bisherige
     * Projekt der Buchung, auch wenn es inzwischen archiviert ist (es darf unverändert bleiben).
     */
    public List<ProjektInfo> projektauswahl(long mitarbeiterId, Rolle rolle, Long bisherigesProjektId) {
        AntragRechte.pruefeAntragsteller(rolle);
        List<ProjektInfo> auswahl = new ArrayList<>(projektAuskunft.aktiveProjekteVon(mitarbeiterId));
        boolean fehlt = auswahl.stream().noneMatch(info -> Objects.equals(info.projektId(), bisherigesProjektId));
        if (bisherigesProjektId != null && fehlt) {
            projektAuskunft.finde(bisherigesProjektId).ifPresent(auswahl::add);
        }
        return auswahl;
    }

    /**
     * Urlaubstage und verbleibender Resturlaub für das Formular. antragId (beim Bearbeiten) und
     * bezugsantragId (bei einer Änderung) werden beim Resturlaub nicht abgezogen. Null, solange
     * der Zeitraum unvollständig oder verkehrt ist.
     */
    @Transactional(readOnly = true)
    public Urlaubsvorschau urlaubsvorschau(long mitarbeiterId, Rolle rolle, Urlaubsart urlaubsart, LocalDate von,
            LocalDate bis, Long antragId, Long bezugsantragId) {
        AntragRechte.pruefeAntragsteller(rolle);
        if (von == null || bis == null || bis.isBefore(von)) {
            return null;
        }
        int tage = abwesenheitsUebernahme.urlaubstage(mitarbeiterId, von, bis);
        if (urlaubsart == Urlaubsart.UNBEZAHLTER_URLAUB) {
            return new Urlaubsvorschau(tage, null);
        }
        int jahr = von.getYear();
        int rest = regeln.resturlaub(mitarbeiterId, jahr, AntragRegelnService.ohneLeere(antragId, bezugsantragId))
                - regeln.urlaubstageImJahr(mitarbeiterId, von, bis, jahr);
        return new Urlaubsvorschau(tage, rest);
    }

    // ---------- intern ----------

    /** Die Geschäftsführung hat keine übergeordnete Stelle: Ihr Antrag wird sofort genehmigt. */
    private <T extends Antrag> T eingereicht(Rolle rolle, T antrag) {
        if (rolle == Rolle.GF) {
            entscheidung.automatischGenehmigen(antrag);
        }
        return antrag;
    }

    /** Legt einen Abwesenheitsantrag an, prüft ihn und speichert ihn. Mit Bezugsantrag ist es eine Änderung. */
    private Abwesenheitsantrag neueAbwesenheit(long mitarbeiterId, AbwesenheitsDaten daten, Long bezugsantragId) {
        Abwesenheitsantrag antrag = new Abwesenheitsantrag();
        antrag.setAntragstellerId(mitarbeiterId);
        antrag.setEingereichtAm(clock.instant());
        antrag.setBezugsantragId(bezugsantragId);
        uebernehmen(antrag, daten);
        regeln.pruefe(antrag);
        return repository.save(antrag);
    }

    /** Legt eine Zeitkorrektur an: Die alten Werte kommen aus der Buchung in M2, die neuen aus dem Formular. */
    private Zeitkorrekturantrag neueZeitkorrektur(long mitarbeiterId, ZeitkorrekturDaten daten, Long bezugsantragId) {
        BuchungInfo buchung = regeln.korrigierbareBuchung(mitarbeiterId, daten.zeiteintragId());
        Zeitkorrekturantrag antrag = new Zeitkorrekturantrag();
        antrag.setAntragstellerId(mitarbeiterId);
        antrag.setEingereichtAm(clock.instant());
        antrag.setBezugsantragId(bezugsantragId);
        antrag.setZeiteintragId(buchung.zeiteintragId());
        antrag.setAlterBeginn(buchung.beginn());
        antrag.setAltesEnde(buchung.ende());
        antrag.setAlterStandort(buchung.standort());
        uebernehmen(antrag, daten);
        regeln.pruefe(antrag);
        return repository.save(antrag);
    }

    /** Liest und sperrt einen eigenen offenen Antrag (US-M5-07: nur eigene offene sind änderbar). */
    private Antrag eigenerOffenerAntrag(long mitarbeiterId, long antragId) {
        // Zeile sperren, damit nicht gleichzeitig eine Entscheidung den Antrag ändert.
        Antrag antrag = repository.findeZumAendern(antragId)
                .filter(gefunden -> Antragstyp.von(gefunden) != null)
                .orElseThrow(() -> new NichtGefundenException("Der Antrag wurde nicht gefunden."));
        if (antrag.getAntragstellerId() != mitarbeiterId) {
            throw new ZugriffVerweigertException("Sie können nur eigene Anträge bearbeiten oder zurückziehen.");
        }
        if (antrag.getStatus() != Antragsstatus.OFFEN) {
            throw new FachlicheException("Nur offene Anträge können bearbeitet oder zurückgezogen werden.");
        }
        return antrag;
    }

    /** Überträgt die Eingaben aus dem Formular in den Antrag. */
    private static void uebernehmen(Abwesenheitsantrag antrag, AbwesenheitsDaten daten) {
        antrag.setArt(daten.art());
        antrag.setUrlaubsart(daten.urlaubsart());
        antrag.setVon(daten.von());
        antrag.setBis(daten.bis());
        antrag.setBegruendung(bereinigt(daten.begruendung()));
    }

    /** Überträgt die gewünschten Werte aus dem Formular in den Antrag. */
    private static void uebernehmen(Zeitkorrekturantrag antrag, ZeitkorrekturDaten daten) {
        antrag.setNeuerBeginn(daten.neuerBeginn());
        antrag.setNeuesEnde(daten.neuesEnde());
        antrag.setNeuerStandort(daten.neuerStandort());
        antrag.setNeuesProjektId(daten.neuesProjektId());
        antrag.setBegruendung(bereinigt(daten.begruendung()));
    }

    /** Leerer Text wird zu null, sonst ohne Leerzeichen am Rand. */
    private static String bereinigt(String text) {
        return text == null || text.isBlank() ? null : text.strip();
    }

    /** Alle Personen, deren Vorgesetzte diese Projektleitung ist, nach Namen sortiert. */
    private List<MitarbeiterInfo> teamVon(long projektleitungId) {
        return mitarbeiterAuskunft.alle().stream()
                .filter(person -> Objects.equals(person.vorgesetzterId(), projektleitungId))
                .sorted(Comparator.comparing(MitarbeiterInfo::nachname).thenComparing(MitarbeiterInfo::vorname))
                .toList();
    }

    /** Der Zeitraum-Filter trifft, wenn sich der Antragszeitraum mit [von, bis] überschneidet (Entscheidung Alper Sayar). */
    private boolean passt(Antrag antrag, AntragFilter filter) {
        if ((filter.typ() != null && filter.typ() != Antragstyp.von(antrag))
                || (filter.status() != null && filter.status() != antrag.getStatus())
                || (filter.mitarbeiterId() != null && filter.mitarbeiterId() != antrag.getAntragstellerId())) {
            return false;
        }
        if (filter.von() == null && filter.bis() == null) {
            return true;
        }
        LocalDate[] zeitraum = antragszeitraum(antrag);
        return zeitraum != null
                && (filter.von() == null || !zeitraum[1].isBefore(filter.von()))
                && (filter.bis() == null || !zeitraum[0].isAfter(filter.bis()));
    }

    /** Filter für Materialanträge; als Zeitraum zählt der Tag der Einreichung. */
    private boolean passt(MaterialantragInfo material, AntragFilter filter) {
        LocalDate eingereicht = LocalDate.ofInstant(material.eingereichtAm(), clock.getZone());
        return (filter.typ() == null || filter.typ() == Antragstyp.MATERIALANPASSUNG)
                && (filter.status() == null || filter.status() == material.status())
                && (filter.mitarbeiterId() == null || filter.mitarbeiterId() == material.antragstellerId())
                && (filter.von() == null || !eingereicht.isBefore(filter.von()))
                && (filter.bis() == null || !eingereicht.isAfter(filter.bis()));
    }

    /** Abwesenheit: von bis bis; Zeitkorrektur: Tag der Buchung; Storno: Zeitraum der stornierten Abwesenheit. */
    private LocalDate[] antragszeitraum(Antrag antrag) {
        if (antrag instanceof Abwesenheitsantrag abwesenheit) {
            return new LocalDate[] {abwesenheit.getVon(), abwesenheit.getBis()};
        }
        if (antrag instanceof Zeitkorrekturantrag korrektur) {
            LocalDate tag = LocalDate.ofInstant(korrektur.getAlterBeginn(), clock.getZone());
            return new LocalDate[] {tag, tag};
        }
        if (antrag.getBezugsantragId() != null) {
            return repository.findById(antrag.getBezugsantragId()).map(this::antragszeitraum).orElse(null);
        }
        return null;
    }

    /**
     * Baut die Anzeige eines Antrags: Namen, Bezugsantrag und je nach Typ Buchung, Projekte, Netto oder Urlaubstage.
     * Wie viele aus dem Team abwesend sind, sieht nur die Projektleitung.
     */
    private AntragAnsicht ansicht(Antrag antrag, boolean fuerProjektleitung) {
        Antrag bezug = antrag.getBezugsantragId() == null ? null
                : repository.findById(antrag.getBezugsantragId()).orElse(null);
        BuchungInfo buchung = null;
        String bisherigesProjekt = null;
        String gewuenschtesProjekt = null;
        Integer netto = null;
        Integer urlaubstage = null;
        Integer abwesend = null;
        Integer teamgroesse = null;
        boolean sondergenehmigung = false;
        // Zeitkorrektur: bisherige Werte aus der Buchung (M2), Projektnamen (M3) und Netto des Wunschstands
        if (antrag instanceof Zeitkorrekturantrag korrektur) {
            buchung = buchungsAuskunft.buchung(korrektur.getZeiteintragId()).orElse(null);
            bisherigesProjekt = buchung == null ? null : projektname(buchung.projektId());
            gewuenschtesProjekt = projektname(korrektur.getNeuesProjektId());
            int pause = buchung == null ? 0 : buchung.pausenMinuten();
            netto = (int) Duration.between(korrektur.getNeuerBeginn(), korrektur.getNeuesEnde()).toMinutes() - pause;
        }
        // Abwesenheit: Urlaubstage laut M2; unbezahlter Urlaub wird als Sondergenehmigung markiert
        if (antrag instanceof Abwesenheitsantrag abwesenheit) {
            if (Antragstyp.von(abwesenheit) == Antragstyp.URLAUB) {
                urlaubstage = abwesenheitsUebernahme.urlaubstage(abwesenheit.getAntragstellerId(),
                        abwesenheit.getVon(), abwesenheit.getBis());
                sondergenehmigung = abwesenheit.getUrlaubsart() == Urlaubsart.UNBEZAHLTER_URLAUB;
            }
            // Wer sonst im Team abwesend ist, ist eine Entscheidungshilfe und geht nur die Projektleitung etwas an.
            if (fuerProjektleitung) {
                List<MitarbeiterInfo> kollegen = kollegenVon(abwesenheit.getAntragstellerId());
                teamgroesse = kollegen.size();
                abwesend = (int) kollegen.stream().filter(kollege -> abwesenheitsUebernahme.ueberschneidetAbwesenheit(
                        kollege.mitarbeiterId(), abwesenheit.getVon(), abwesenheit.getBis())).count();
            }
        }
        return new AntragAnsicht(antrag, Antragstyp.von(antrag), name(antrag.getAntragstellerId()),
                antrag.getEntscheiderId() == null ? null : name(antrag.getEntscheiderId()), bezug, buchung,
                bisherigesProjekt, gewuenschtesProjekt, netto, urlaubstage, abwesend, teamgroesse, sondergenehmigung);
    }

    /** Aktive Personen mit demselben Vorgesetzten, ohne die Person selbst. */
    private List<MitarbeiterInfo> kollegenVon(long mitarbeiterId) {
        Long vorgesetzter = mitarbeiterAuskunft.finde(mitarbeiterId).map(MitarbeiterInfo::vorgesetzterId).orElse(null);
        return mitarbeiterAuskunft.aktive().stream()
                .filter(person -> person.mitarbeiterId() != mitarbeiterId)
                .filter(person -> vorgesetzter != null && vorgesetzter.equals(person.vorgesetzterId()))
                .toList();
    }

    /** Name einer Person, „Unbekannt“ wenn M1 sie nicht kennt. */
    private String name(long mitarbeiterId) {
        return mitarbeiterAuskunft.finde(mitarbeiterId).map(MitarbeiterInfo::name).orElse("Unbekannt");
    }

    /** Name eines Projekts aus M3, „ohne Projekt“ bei null. */
    private String projektname(Long projektId) {
        if (projektId == null) {
            return "ohne Projekt";
        }
        return projektAuskunft.finde(projektId).map(ProjektInfo::name).orElse("Projekt " + projektId);
    }
}
