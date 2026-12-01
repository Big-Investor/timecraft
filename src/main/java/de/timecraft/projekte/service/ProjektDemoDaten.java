package de.timecraft.projekte.service;

import de.timecraft.benutzer.api.MitarbeiterAuskunft;
import de.timecraft.benutzer.api.MitarbeiterInfo;
import de.timecraft.projekte.model.Projekt;
import de.timecraft.projekte.model.ProjektStatus;
import de.timecraft.projekte.model.Projektzuordnung;
import de.timecraft.projekte.repository.ProjektRepository;
import de.timecraft.projekte.repository.ProjektzuordnungRepository;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.annotation.Profile;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Legt nach dem Start erfundene Demoprojekte an, aber nur, wenn es noch kein Projekt gibt und alle
 * benötigten Demo-Personen von M1 vorhanden sind. Die Personen werden über ihre Personalnummer gesucht.
 * Läuft nach dem vollständigen Start, damit M1 seine Personen vorher angelegt hat. Nicht in Tests.
 *
 * @author Tim Stukenbröker
 */
@Component
@Profile("!test")
public class ProjektDemoDaten {

    // Personalnummern der Demo-Personen, die M1 beim ersten Start anlegt (Vorname im Namen der Konstante).
    private static final String LENA = "1004";
    private static final String JONAS = "1012";
    private static final String MEHMET = "1015";
    private static final String ANNA = "1018";
    private static final String FELIX = "1021";

    private final ProjektRepository projektRepository;
    private final ProjektzuordnungRepository zuordnungRepository;
    private final MitarbeiterAuskunft mitarbeiterAuskunft;
    private final Clock clock;

    public ProjektDemoDaten(ProjektRepository projektRepository, ProjektzuordnungRepository zuordnungRepository,
            MitarbeiterAuskunft mitarbeiterAuskunft, Clock clock) {
        this.projektRepository = projektRepository;
        this.zuordnungRepository = zuordnungRepository;
        this.mitarbeiterAuskunft = mitarbeiterAuskunft;
        this.clock = clock;
    }

    /**
     * Legt vier aktive Projekte und ein archiviertes an, alle unter der Projektleitung Lena, und ordnet
     * ihnen die Demo-Mitarbeiter zu. Tut nichts, wenn es schon Projekte gibt oder eine der fünf
     * Demo-Personen bei M1 fehlt (z. B. in einer eigenen, schon befüllten Datenbank).
     */
    @EventListener(ApplicationReadyEvent.class)
    @Transactional
    public void anlegenFallsLeer() {
        if (projektRepository.count() > 0) {
            return;
        }
        Map<String, Long> ids = mitarbeiterAuskunft.aktive().stream()
                .collect(Collectors.toMap(MitarbeiterInfo::personalnummer, MitarbeiterInfo::mitarbeiterId));
        if (!ids.keySet().containsAll(List.of(LENA, JONAS, MEHMET, ANNA, FELIX))) {
            return;
        }
        long leitung = ids.get(LENA);
        Projekt kueche = speichern(leitung, "Einbauküche Familie Wagner", "Küche aus Eiche mit Kochinsel.",
                LocalDate.of(2026, 10, 5), LocalDate.of(2026, 11, 13));
        Projekt treppe = speichern(leitung, "Treppe Altbau Lindenstraße", "Wangentreppe, Buche geölt.",
                LocalDate.of(2026, 10, 12), LocalDate.of(2026, 11, 20));
        Projekt laden = speichern(leitung, "Ladenbau Bäckerei Krause", "Verkaufstheke und Regale.",
                LocalDate.of(2026, 10, 19), LocalDate.of(2026, 12, 18));
        Projekt fenster = speichern(leitung, "Fenstertausch Grundschule Brake", null,
                LocalDate.of(2026, 11, 2), LocalDate.of(2026, 11, 27));
        Projekt schrank = speichern(leitung, "Einbauschrank Praxis Dr. Ohm", "Abgeschlossen im Juli.",
                LocalDate.of(2026, 6, 1), LocalDate.of(2026, 7, 31));
        schrank.setStatus(ProjektStatus.ARCHIVIERT);

        zuordnen(kueche, ids.get(JONAS), ids.get(MEHMET), ids.get(ANNA), ids.get(FELIX));
        zuordnen(treppe, ids.get(JONAS), ids.get(ANNA));
        zuordnen(laden, ids.get(FELIX));
        zuordnen(fenster, ids.get(MEHMET), ids.get(ANNA));
        zuordnen(schrank, ids.get(JONAS));
    }

    private Projekt speichern(long projektleitungId, String name, String beschreibung, LocalDate start, LocalDate ziel) {
        return projektRepository.save(new Projekt(projektleitungId, name, beschreibung, start, ziel));
    }

    private void zuordnen(Projekt projekt, long... mitarbeiterIds) {
        LocalDateTime jetzt = LocalDateTime.now(clock);
        for (long mitarbeiterId : mitarbeiterIds) {
            zuordnungRepository.save(new Projektzuordnung(mitarbeiterId, projekt.getProjektId(), jetzt));
        }
    }
}
