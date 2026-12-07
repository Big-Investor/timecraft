package de.timecraft.material.service;

import de.timecraft.benutzer.api.Rolle;
import de.timecraft.geruest.common.FachlicheException;
import de.timecraft.geruest.common.NichtGefundenException;
import de.timecraft.geruest.common.ZugriffVerweigertException;
import de.timecraft.material.api.MaterialInfo;
import de.timecraft.material.model.Einheit;
import de.timecraft.material.model.Material;
import de.timecraft.material.model.Materialposition;
import de.timecraft.material.model.Materialrueckmeldung;
import de.timecraft.material.repository.MaterialpositionRepository;
import de.timecraft.material.repository.MaterialrueckmeldungRepository;
import de.timecraft.zeiterfassung.api.BuchungInfo;
import de.timecraft.zeiterfassung.api.BuchungsAuskunft;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Materialrueckmeldung beim Ausstempeln (FA-M4-K2): Wer eine Projektbuchung beendet, meldet freiwillig,
 * wie viel von den eingeplanten Materialien verbraucht wurde. Einmal je Buchung, ohne Preise.
 *
 * @author Tharsan Arumuganathar
 */
@Service
public class MaterialrueckmeldungService {

    private final MaterialrueckmeldungRepository repository;
    private final MaterialpositionRepository positionRepository;
    private final BuchungsAuskunft buchungsAuskunft;
    private final ProjektZugriff projektZugriff;
    private final Clock clock;

    /**
     * @param repository Rueckmeldungen
     * @param positionRepository Materialpositionen
     * @param buchungsAuskunft Buchungen aus M2
     * @param projektZugriff Rechte fuer die Verbrauchsuebersicht
     * @param clock Uhr (Europe/Berlin)
     */
    public MaterialrueckmeldungService(MaterialrueckmeldungRepository repository,
            MaterialpositionRepository positionRepository, BuchungsAuskunft buchungsAuskunft,
            ProjektZugriff projektZugriff, Clock clock) {
        this.repository = repository;
        this.positionRepository = positionRepository;
        this.buchungsAuskunft = buchungsAuskunft;
        this.projektZugriff = projektZugriff;
        this.clock = clock;
    }

    /**
     * Eingeplante Materialien des Projekts einer eigenen, beendeten Buchung; leer, wenn die Buchung kein
     * Projekt hat, das Projekt kein Material hat oder schon zurueckgemeldet wurde.
     *
     * @param mitarbeiterId angemeldete Person
     * @param rolle Rolle der angemeldeten Person, null heisst nicht angemeldet
     * @param zeiteintragId beendete Buchung
     * @return Materialien ohne Preise
     */
    @Transactional(readOnly = true)
    public List<MaterialInfo> materialienZurBuchung(long mitarbeiterId, Rolle rolle, long zeiteintragId) {
        BuchungInfo buchung = eigeneBeendeteBuchung(mitarbeiterId, rolle, zeiteintragId);
        if (buchung.projektId() == null || repository.existsByZeiteintragId(zeiteintragId)) {
            return List.of();
        }
        return positionRepository.findByProjektIdOrderByIdAsc(buchung.projektId()).stream()
                .map(Materialposition::getMaterial)
                .map(m -> new MaterialInfo(m.getId(), m.getBezeichnung(), m.getEinheit().kuerzel()))
                .toList();
    }

    /**
     * Speichert die verbrauchten Mengen; leere Felder werden uebergangen.
     *
     * @param mitarbeiterId angemeldete Person
     * @param rolle Rolle der angemeldeten Person, null heisst nicht angemeldet
     * @param zeiteintragId beendete Buchung
     * @param mengeJeMaterialId verbrauchte Menge je Material-ID
     */
    @Transactional
    public void melden(long mitarbeiterId, Rolle rolle, long zeiteintragId, Map<Long, BigDecimal> mengeJeMaterialId) {
        BuchungInfo buchung = eigeneBeendeteBuchung(mitarbeiterId, rolle, zeiteintragId);
        if (buchung.projektId() == null) {
            throw new FachlicheException("Diese Buchung gehört zu keinem Projekt.");
        }
        if (repository.existsByZeiteintragId(zeiteintragId)) {
            throw new FachlicheException("Für diese Buchung wurde das Material schon zurückgemeldet.");
        }
        LocalDateTime jetzt = LocalDateTime.now(clock);
        int gespeichert = 0;
        for (Map.Entry<Long, BigDecimal> eintrag : mengeJeMaterialId.entrySet()) {
            if (eintrag.getValue() == null) {
                continue;
            }
            Materialposition position = positionRepository
                    .findByProjektIdAndMaterialId(buchung.projektId(), eintrag.getKey())
                    .orElseThrow(() -> new FachlicheException("Dieses Material ist im Projekt nicht eingeplant."));
            BigDecimal menge = Betraege.pruefeMenge(eintrag.getValue(), "die verbrauchte Menge");
            repository.save(new Materialrueckmeldung(position, zeiteintragId, mitarbeiterId, menge, jetzt));
            gespeichert++;
        }
        if (gespeichert == 0) {
            throw new FachlicheException("Bitte geben Sie mindestens eine verbrauchte Menge ein.");
        }
    }

    /**
     * Zurueckgemeldeter Verbrauch je Material, fuer alle, die die Materialplanung sehen.
     *
     * @param mitarbeiterId angemeldete Person
     * @param rolle Rolle der angemeldeten Person, null heisst nicht angemeldet
     * @param projektId Projekt
     * @return Soll-Menge und Summe des Verbrauchs, nur Materialien mit Rueckmeldung
     */
    @Transactional(readOnly = true)
    public List<Verbrauch> verbrauch(long mitarbeiterId, Rolle rolle, long projektId) {
        projektZugriff.pruefeKostensicht(mitarbeiterId, rolle, projektId);
        Map<Long, BigDecimal> summe = new HashMap<>();
        for (Materialrueckmeldung rueckmeldung : repository.findByMaterialpositionProjektId(projektId)) {
            summe.merge(rueckmeldung.getMaterialposition().getId(), rueckmeldung.getMenge(), BigDecimal::add);
        }
        return positionRepository.findByProjektIdOrderByIdAsc(projektId).stream()
                .filter(p -> summe.containsKey(p.getId()))
                .map(p -> verbrauch(p, summe.get(p.getId())))
                .toList();
    }

    private static Verbrauch verbrauch(Materialposition position, BigDecimal verbraucht) {
        Material material = position.getMaterial();
        return new Verbrauch(material.getBezeichnung(), material.getEinheit(), position.getSollMenge(), verbraucht);
    }

    private BuchungInfo eigeneBeendeteBuchung(long mitarbeiterId, Rolle rolle, long zeiteintragId) {
        Rechte.pruefeAngemeldet(rolle);
        BuchungInfo buchung = buchungsAuskunft.buchung(zeiteintragId)
                .orElseThrow(() -> new NichtGefundenException("Die Buchung wurde nicht gefunden."));
        if (buchung.mitarbeiterId() != mitarbeiterId) {
            throw new ZugriffVerweigertException("Sie können nur Material zu Ihren eigenen Buchungen zurückmelden.");
        }
        if (buchung.laeuft()) {
            throw new FachlicheException("Bitte stempeln Sie zuerst aus.");
        }
        return buchung;
    }

    /**
     * @param bezeichnung Material
     * @param einheit Einheit
     * @param sollMenge geplante Menge
     * @param verbraucht Summe der Rueckmeldungen
     */
    public record Verbrauch(String bezeichnung, Einheit einheit, BigDecimal sollMenge, BigDecimal verbraucht) {
    }
}
