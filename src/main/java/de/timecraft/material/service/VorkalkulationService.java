package de.timecraft.material.service;

import de.timecraft.benutzer.api.Rolle;
import de.timecraft.geruest.common.FachlicheException;
import de.timecraft.geruest.common.NichtGefundenException;
import de.timecraft.material.model.Material;
import de.timecraft.material.model.Materialposition;
import de.timecraft.material.model.Materialprotokoll;
import de.timecraft.material.model.Protokollaktion;
import de.timecraft.material.repository.MaterialRepository;
import de.timecraft.material.repository.MaterialpositionRepository;
import de.timecraft.material.repository.MaterialprotokollRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Materialplanung (Soll) und Vorkalkulation eines Projekts (FA-M4-02, FA-M4-03).
 * Jedes Material steht hoechstens einmal im Projekt; spaetere Erhoehungen laufen ueber einen Antrag.
 *
 * @author Tharsan Arumuganathar
 */
@Service
public class VorkalkulationService {

    private final MaterialRepository materialRepository;
    private final MaterialpositionRepository positionRepository;
    private final MaterialprotokollRepository protokollRepository;
    private final ProjektZugriff projektZugriff;
    private final Clock clock;

    /**
     * @param materialRepository Materialstamm
     * @param positionRepository Materialpositionen
     * @param protokollRepository Materialprotokoll
     * @param projektZugriff Projekte und projektbezogene Rechte
     * @param clock Uhr (Europe/Berlin)
     */
    public VorkalkulationService(MaterialRepository materialRepository, MaterialpositionRepository positionRepository,
            MaterialprotokollRepository protokollRepository, ProjektZugriff projektZugriff, Clock clock) {
        this.materialRepository = materialRepository;
        this.positionRepository = positionRepository;
        this.protokollRepository = protokollRepository;
        this.projektZugriff = projektZugriff;
        this.clock = clock;
    }

    /**
     * Bucht ein Material mit Soll-Menge ins Projekt und protokolliert GEBUCHT (eine Transaktion).
     *
     * @param mitarbeiterId angemeldete Person (verantwortliche Projektleitung)
     * @param rolle Rolle der angemeldeten Person, null heisst nicht angemeldet
     * @param projektId aktives Projekt
     * @param materialId aktives Material, noch nicht im Projekt
     * @param sollMenge geplante Menge, groesser als 0
     * @return gespeicherte Position
     */
    @Transactional
    public Materialposition positionHinzufuegen(long mitarbeiterId, Rolle rolle, long projektId, long materialId,
            BigDecimal sollMenge) {
        ProjektZugriff.pruefeAktiv(projektZugriff.pruefeVerantwortlich(mitarbeiterId, rolle, projektId));
        BigDecimal menge = Betraege.pruefeMenge(sollMenge, "die Soll-Menge");
        Material material = materialRepository.findById(materialId)
                .orElseThrow(() -> new NichtGefundenException("Das Material wurde nicht gefunden."));
        if (!material.isAktiv()) {
            throw new FachlicheException("Das Material ist deaktiviert und kann nicht mehr eingeplant werden.");
        }
        if (positionRepository.existsByProjektIdAndMaterialId(projektId, materialId)) {
            throw new FachlicheException("Das Material ist in diesem Projekt bereits eingeplant. "
                    + "Mehr Menge bitte über einen Mehrbedarf beantragen.");
        }
        Materialposition position = positionRepository.save(new Materialposition(projektId, material, menge));
        protokollRepository.save(new Materialprotokoll(position, mitarbeiterId, LocalDateTime.now(clock),
                Protokollaktion.GEBUCHT, null, menge));
        return position;
    }

    /**
     * Vorkalkulation mit Preisen: verantwortliche Projektleitung, Geschaeftsfuehrung und Admin.
     *
     * @param mitarbeiterId angemeldete Person
     * @param rolle Rolle der angemeldeten Person, null heisst nicht angemeldet
     * @param projektId Projekt
     * @return Zeilen und Summen
     */
    @Transactional(readOnly = true)
    public Vorkalkulation vorkalkulation(long mitarbeiterId, Rolle rolle, long projektId) {
        projektZugriff.pruefeKostensicht(mitarbeiterId, rolle, projektId);
        return Vorkalkulation.berechne(positionRepository.findByProjektIdOrderByIdAsc(projektId));
    }

    /**
     * Projekte fuer die Materialuebersicht: verantwortete (Projektleitung) bzw. alle (Geschaeftsfuehrung, Admin).
     *
     * @param mitarbeiterId angemeldete Person
     * @param rolle Rolle der angemeldeten Person (Projektleitung, Geschaeftsfuehrung oder Admin)
     * @return verantwortete Projekte (Projektleitung) bzw. alle (Geschaeftsfuehrung, Admin)
     */
    @Transactional(readOnly = true)
    public List<Projektkopf> projekte(long mitarbeiterId, Rolle rolle) {
        return projektZugriff.projekteMitKostensicht(mitarbeiterId, rolle).stream()
                .map(p -> Projektkopf.aus(p, mitarbeiterId, rolle)).toList();
    }

    /**
     * Kopf der Materialplanung eines Projekts: verantwortliche Projektleitung, Geschaeftsfuehrung und Admin.
     *
     * @param mitarbeiterId angemeldete Person
     * @param rolle Rolle der angemeldeten Person (Projektleitung, Geschaeftsfuehrung oder Admin)
     * @param projektId Projekt
     * @return Kopfdaten der Materialplanung
     */
    @Transactional(readOnly = true)
    public Projektkopf projektkopf(long mitarbeiterId, Rolle rolle, long projektId) {
        return Projektkopf.aus(projektZugriff.pruefeKostensicht(mitarbeiterId, rolle, projektId), mitarbeiterId,
                rolle);
    }
}
