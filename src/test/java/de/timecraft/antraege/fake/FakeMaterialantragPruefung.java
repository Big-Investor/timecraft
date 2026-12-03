package de.timecraft.antraege.fake;

import de.timecraft.antraege.model.Antragsstatus;
import de.timecraft.benutzer.api.Rolle;
import de.timecraft.geruest.common.FachlicheException;
import de.timecraft.geruest.common.ZugriffVerweigertException;
import de.timecraft.material.api.MaterialantragInfo;
import de.timecraft.material.api.MaterialantragPruefung;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Aufzeichnender Ersatz fuer die Schnittstelle MaterialantragPruefung von M4, nur fuer die Tests von M5
 * (keine Bean, siehe M5Testumgebung). Wie M4 duerfen nur Projektleitung und Geschaeftsfuehrung lesen und
 * entscheiden, und eine Ablehnung braucht einen Kommentar.
 *
 * @author Alper Sayar
 */
public class FakeMaterialantragPruefung implements MaterialantragPruefung {

    private final Map<Long, MaterialantragInfo> antraege = new LinkedHashMap<>();
    private final List<String> aufrufe = new ArrayList<>();

    /** Offener Antrag: 2,5 m² Multiplex auf "Einbauküche Wagner", 105 € Kostendifferenz. */
    public static MaterialantragInfo offen(long antragId, long antragstellerId, Instant eingereichtAm) {
        return new MaterialantragInfo(antragId, antragstellerId, FakeProjektAuskunft.KUECHE, "Einbauküche Wagner",
                "Multiplex Birke 18 mm", "m²", new BigDecimal("16.00"), new BigDecimal("2.50"),
                new BigDecimal("18.50"), new BigDecimal("105.00"), "Verschnitt: Hochschrankseiten",
                Antragsstatus.OFFEN, eingereichtAm, null, null, null);
    }

    public void hinzufuegen(MaterialantragInfo antrag) {
        antraege.put(antrag.antragId(), antrag);
    }

    /** Aufrufe wie "freigeben 900 durch 2" oder "ablehnen 900 durch 2: Kommentar". */
    public List<String> aufrufe() {
        return List.copyOf(aufrufe);
    }

    public void leeren() {
        antraege.clear();
        aufrufe.clear();
    }

    @Override
    public List<MaterialantragInfo> antraegeZurPruefung(long mitarbeiterId, Rolle rolle) {
        pruefeLeitung(rolle);
        return List.copyOf(antraege.values());
    }

    @Override
    public void freigeben(long mitarbeiterId, Rolle rolle, long antragId) {
        pruefeLeitung(rolle);
        aufrufe.add("freigeben " + antragId + " durch " + mitarbeiterId);
    }

    @Override
    public void ablehnen(long mitarbeiterId, Rolle rolle, long antragId, String kommentar) {
        pruefeLeitung(rolle);
        if (kommentar == null || kommentar.isBlank()) {
            throw new FachlicheException("Bitte begründen Sie die Ablehnung.");
        }
        aufrufe.add("ablehnen " + antragId + " durch " + mitarbeiterId + ": " + kommentar);
    }

    private static void pruefeLeitung(Rolle rolle) {
        if (rolle == null || !rolle.istLeitung()) {
            throw new ZugriffVerweigertException("Das darf nur die verantwortliche Projektleitung oder die Geschäftsführung.");
        }
    }
}
