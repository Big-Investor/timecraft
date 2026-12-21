package de.timecraft.antraege.service;

import de.timecraft.antraege.model.Antragsstatus;
import de.timecraft.antraege.model.Antragstyp;
import de.timecraft.material.api.MaterialantragInfo;
import java.time.Instant;

/**
 * Ein Eintrag der Seite "Anträge prüfen": entweder ein Antrag von M5 ({@code antrag}) oder ein
 * Materialanpassungsantrag aus M4 ({@code material}); genau eines der beiden Felder ist gesetzt.
 *
 * @param antrag M5-Antrag mit Prüfdaten, sonst null
 * @param material Materialantrag aus M4, sonst null
 * @param antragstellerName Name der Person, die den Antrag gestellt hat
 * @param entscheiderName Name der Person, die entschieden hat, sonst null
 *
 * @author Alper Sayar
 */
public record Pruefeintrag(AntragAnsicht antrag, MaterialantragInfo material, String antragstellerName,
        String entscheiderName) {

    /** True, wenn der Eintrag ein Materialantrag aus M4 ist. */
    public boolean istMaterial() {
        return material != null;
    }

    /** ID des Antrags; M5- und Materialanträge stehen in derselben Tabelle antrag, die IDs sind also eindeutig. */
    public long antragId() {
        return istMaterial() ? material.antragId() : antrag.antrag().getId();
    }

    /** Typ für Anzeige und Filter, bei Materialanträgen MATERIALANPASSUNG. */
    public Antragstyp typ() {
        return istMaterial() ? Antragstyp.MATERIALANPASSUNG : antrag.typ();
    }

    public Antragsstatus status() {
        return istMaterial() ? material.status() : antrag.antrag().getStatus();
    }

    public long antragstellerId() {
        return istMaterial() ? material.antragstellerId() : antrag.antrag().getAntragstellerId();
    }

    public Instant eingereichtAm() {
        return istMaterial() ? material.eingereichtAm() : antrag.antrag().getEingereichtAm();
    }
}
