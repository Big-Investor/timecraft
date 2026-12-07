package de.timecraft.material.api;

import de.timecraft.antraege.model.Antragsstatus;
import java.math.BigDecimal;
import java.time.Instant;

/**
 * Ein Materialanpassungsantrag (Mehrbedarf) fuer die gemeinsame Pruefansicht in M5.
 * Personen und Projekte nur per ID; Namen holt der Aufrufer selbst.
 *
 * @param antragId Antrag
 * @param antragstellerId Person, die den Mehrbedarf gestellt hat
 * @param projektId Projekt der Materialposition
 * @param projektname Name des Projekts
 * @param material Bezeichnung des Materials
 * @param einheit Einheit als Text (z. B. "m²")
 * @param alteMenge Soll-Menge vor der Freigabe
 * @param zusatzmenge beantragte zusaetzliche Menge
 * @param neueMenge Soll-Menge nach der Freigabe
 * @param kostendifferenz Zusatzmenge mal Einkaufspreis
 * @param begruendung Begruendung des Antrags
 * @param status Status des Antrags
 * @param eingereichtAm Zeitpunkt des Antrags
 * @param entscheiderId Person, die entschieden hat, sonst null
 * @param entschiedenAm Zeitpunkt der Entscheidung, sonst null
 * @param entscheidungshinweis Kommentar der Entscheidung, sonst null
 *
 * @author Alper Sayar
 */
public record MaterialantragInfo(long antragId, long antragstellerId, long projektId, String projektname,
        String material, String einheit, BigDecimal alteMenge, BigDecimal zusatzmenge, BigDecimal neueMenge,
        BigDecimal kostendifferenz, String begruendung, Antragsstatus status, Instant eingereichtAm,
        Long entscheiderId, Instant entschiedenAm, String entscheidungshinweis) {
}
