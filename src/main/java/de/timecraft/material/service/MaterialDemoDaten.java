package de.timecraft.material.service;

import de.timecraft.benutzer.api.Rolle;
import de.timecraft.material.model.Einheit;
import de.timecraft.material.model.Material;
import de.timecraft.material.model.Materialanpassungsantrag;
import de.timecraft.material.model.Materialposition;
import de.timecraft.projekte.api.ProjektAuskunft;
import de.timecraft.projekte.api.ProjektInfo;
import java.math.BigDecimal;
import java.util.Optional;
import org.springframework.boot.availability.AvailabilityChangeEvent;
import org.springframework.boot.availability.ReadinessState;
import org.springframework.context.annotation.Profile;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Legt nach dem Start Material, Planung und Mehrbedarfe wie in den Mockups an, wenn der Materialstamm leer ist
 * und es das Kuechenprojekt der Demodaten von M3 gibt. Laeuft ueber die Services, also mit denselben Regeln wie
 * die Oberflaeche. Nicht in Tests.
 *
 * @author Tharsan Arumuganathar
 */
@Component
@Profile("!test")
public class MaterialDemoDaten {

    private static final String KUECHE = "Einbauküche Familie Wagner";

    private final MaterialService materialService;
    private final VorkalkulationService vorkalkulation;
    private final AnpassungsantragService antraege;
    private final KostenService kostenService;
    private final ProjektAuskunft projektAuskunft;

    /**
     * @param materialService legt den Materialstamm an
     * @param vorkalkulation plant die Positionen
     * @param antraege stellt und entscheidet die Beispiel-Mehrbedarfe
     * @param kostenService setzt den Angebotspreis
     * @param projektAuskunft sucht das Demoprojekt
     */
    public MaterialDemoDaten(MaterialService materialService, VorkalkulationService vorkalkulation,
            AnpassungsantragService antraege, KostenService kostenService, ProjektAuskunft projektAuskunft) {
        this.materialService = materialService;
        this.vorkalkulation = vorkalkulation;
        this.antraege = antraege;
        this.kostenService = kostenService;
        this.projektAuskunft = projektAuskunft;
    }

    /**
     * Laeuft, wenn die Anwendung bereit ist: Erst dann sind die Demodaten von M1 und M3 sicher angelegt.
     *
     * @param ereignis Wechsel der Bereitschaft
     */
    @EventListener
    @Transactional
    public void beiBereitschaft(AvailabilityChangeEvent<ReadinessState> ereignis) {
        if (ereignis.getState() == ReadinessState.ACCEPTING_TRAFFIC) {
            anlegenFallsLeer();
        }
    }

    private void anlegenFallsLeer() {
        Optional<ProjektInfo> kueche = projektAuskunft.alle().stream()
                .filter(p -> p.aktiv() && p.name().equals(KUECHE) && p.angebotspreis() == null)
                .filter(p -> !projektAuskunft.zugeordneteMitarbeiter(p.projektId()).isEmpty())
                .findFirst();
        if (kueche.isPresent() && materialService.alle(Rolle.ADMIN).isEmpty()) {
            anlegen(kueche.get());
        }
    }

    private void anlegen(ProjektInfo projekt) {
        long projektId = projekt.projektId();
        long leitung = projekt.projektleitungId();
        long mitarbeiter = projektAuskunft.zugeordneteMitarbeiter(projektId).stream().min(Long::compare).orElseThrow();
        Material eiche = material("ART-1102", "Eiche Massivholzplatte 26 mm", "Holz", Einheit.QUADRATMETER,
                "89.50", "129.00");
        Material multiplex = material("ART-1215", "Multiplex Birke 18 mm", "Holz", Einheit.QUADRATMETER,
                "42.00", "61.00");
        Material arbeitsplatte = material("ART-2040", "Arbeitsplatte Schichtstoff 38 mm", "Platten",
                Einheit.LAUFMETER, "68.00", "98.00");
        Material topfband = material("ART-3301", "Topfband-Scharnier 110°", "Beschläge", Einheit.STUECK,
                "3.20", "5.90");
        Material auszug = material("ART-3410", "Vollauszug-Schubkastenführung", "Beschläge", Einheit.STUECK,
                "24.50", "39.00");
        material("ART-1330", "Sockelblende Alu", "Profile", Einheit.LAUFMETER, "12.40", "19.90");

        Materialposition eichePosition = planen(projekt, eiche, "12.0");
        Materialposition multiplexPosition = planen(projekt, multiplex, "16.0");
        planen(projekt, arbeitsplatte, "4.2");
        planen(projekt, topfband, "36");
        planen(projekt, auszug, "8");
        kostenService.setzeAngebotspreis(leitung, Rolle.PROJEKTLEITUNG, projektId, new BigDecimal("9800.00"));

        Materialanpassungsantrag genehmigt = antraege.einreichen(mitarbeiter, Rolle.MITARBEITER,
                multiplexPosition.getId(), new BigDecimal("2.5"), null, "Verschnitt bei Hochschrankseiten");
        antraege.freigeben(leitung, Rolle.PROJEKTLEITUNG, genehmigt.getId());
        antraege.einreichen(mitarbeiter, Rolle.MITARBEITER, eichePosition.getId(), new BigDecimal("1.5"),
                Mehrbedarfsgrund.VERSCHNITT, "Astlöcher in zwei Platten, Seitenteile neu zugeschnitten.");
    }

    private Material material(String nummer, String bezeichnung, String kategorie, Einheit einheit, String ek,
            String vk) {
        return materialService.anlegen(Rolle.ADMIN, new MaterialDaten(nummer, bezeichnung, kategorie, einheit,
                new BigDecimal(ek), new BigDecimal(vk)));
    }

    private Materialposition planen(ProjektInfo projekt, Material material, String menge) {
        return vorkalkulation.positionHinzufuegen(projekt.projektleitungId(), Rolle.PROJEKTLEITUNG,
                projekt.projektId(), material.getId(), new BigDecimal(menge));
    }
}
