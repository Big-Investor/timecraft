package de.timecraft.antraege.service;

import de.timecraft.antraege.model.Abwesenheitsantrag;
import de.timecraft.antraege.model.Antrag;
import de.timecraft.antraege.model.Antragsstatus;
import de.timecraft.antraege.model.Antragstyp;
import de.timecraft.antraege.model.Stornoantrag;
import de.timecraft.antraege.model.Zeitkorrekturantrag;
import de.timecraft.antraege.repository.AntragRepository;
import de.timecraft.benutzer.api.Rolle;
import de.timecraft.geruest.common.FachlicheException;
import de.timecraft.geruest.common.NichtGefundenException;
import de.timecraft.geruest.common.ZugriffVerweigertException;
import de.timecraft.material.api.MaterialantragPruefung;
import de.timecraft.zeiterfassung.api.AbwesenheitsUebernahme;
import de.timecraft.zeiterfassung.api.AenderungsArt;
import de.timecraft.zeiterfassung.api.BuchungsAenderung;
import java.time.Clock;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Genehmigen und Ablehnen durch die zuständige Projektleitung bzw. Geschäftsführung (UC-M5-08, UC-M5-09).
 * <p>
 * Der Antrag wird gesperrt gelesen, damit ihn niemand gleichzeitig entscheidet (FA-M5-16). Vor der
 * Genehmigung prüft der Service Zuständigkeit, Status und Fachregeln erneut.
 * <p>
 * Bei einer Genehmigung ändern sich Antrag und Fachdaten in M2 in einer Transaktion (FA-M5-13,
 * QA-M5-02): Abwesenheit anlegen oder aufheben, Buchung korrigieren. Wirft M2 einen Fehler, rollt alles
 * zurück und der Antrag bleibt offen. Eine Ablehnung ändert keine Fachdaten (FA-M5-14).
 * Materialanträge entscheidet M4 selbst; dieser Service reicht sie nur nach der Rollenprüfung weiter.
 *
 * @author Alper Sayar
 */
@Service
public class EntscheidungService {

    private final AntragRepository repository;
    private final AntragRegelnService regeln;
    private final AbwesenheitsUebernahme abwesenheitsUebernahme;
    private final BuchungsAenderung buchungsAenderung;
    private final Clock clock;
    private final MaterialantragPruefung materialantraege;

    /** "@Lazy": Spring holt die Schnittstellen von M2 und M4 erst beim ersten Aufruf (wie M3 und M6). */
    public EntscheidungService(AntragRepository repository, AntragRegelnService regeln,
            @Lazy AbwesenheitsUebernahme abwesenheitsUebernahme, @Lazy BuchungsAenderung buchungsAenderung, Clock clock,
            @Lazy MaterialantragPruefung materialantraege) {
        this.repository = repository;
        this.regeln = regeln;
        this.abwesenheitsUebernahme = abwesenheitsUebernahme;
        this.buchungsAenderung = buchungsAenderung;
        this.clock = clock;
        this.materialantraege = materialantraege;
    }

    /**
     * Genehmigt einen offenen Antrag (UC-M5-08).
     * <p>
     * Zuständigkeit, Status und Fachregeln werden erneut geprüft. Danach ändert M2 die Fachdaten und der
     * Antrag bekommt Status, Entscheider und Zeitpunkt, alles in einer Transaktion. So ist nie nur eines
     * davon gespeichert (QA-M5-02).
     */
    @Transactional
    public void genehmigen(long entscheiderId, Rolle rolle, long antragId, String hinweis) {
        Antrag antrag = offenerZustaendigerAntrag(entscheiderId, rolle, antragId, hinweis);
        // Seit dem Antrag kann sich etwas geändert haben (z. B. eine neue Abwesenheit), deshalb erneut prüfen.
        regeln.pruefe(antrag);
        // Erst M2 ändern, dann den Status setzen: Wirft M2 einen Fehler, rollt die Transaktion alles zurück.
        fachdatenUebernehmen(antrag, entscheiderId);
        entscheiden(antrag, Antragsstatus.GENEHMIGT, entscheiderId, hinweis);
    }

    /**
     * Lehnt einen offenen Antrag ab (UC-M5-09).
     * <p>
     * Fachdaten bleiben unverändert (FA-M5-14). Der optionale Hinweis ist für den Antragsteller in
     * „Meine Anträge“ sichtbar (FA-M5-18).
     */
    @Transactional
    public void ablehnen(long entscheiderId, Rolle rolle, long antragId, String hinweis) {
        Antrag antrag = offenerZustaendigerAntrag(entscheiderId, rolle, antragId, hinweis);
        entscheiden(antrag, Antragsstatus.ABGELEHNT, entscheiderId, hinweis);
    }

    /**
     * Genehmigt einen Materialanpassungsantrag aus der gemeinsamen Prüfansicht. Zuständigkeit,
     * Status und Mengenänderung prüft und schreibt M4 (verantwortliche Projektleitung oder Geschäftsführung).
     */
    public void materialGenehmigen(long entscheiderId, Rolle rolle, long antragId) {
        AntragRechte.pruefeProjektleitung(rolle);
        materialantraege.freigeben(entscheiderId, rolle, antragId);
    }

    /** Lehnt einen Materialanpassungsantrag ab; bei M4 ist der Kommentar Pflicht, die Mengen bleiben gleich. */
    public void materialAblehnen(long entscheiderId, Rolle rolle, long antragId, String kommentar) {
        AntragRechte.pruefeProjektleitung(rolle);
        materialantraege.ablehnen(entscheiderId, rolle, antragId, kommentar);
    }

    /**
     * Eigener Antrag der Geschäftsführung: ohne Prüfung durch eine zweite Person übernehmen. Nur für den
     * AntragService, direkt nach dem Speichern und in dessen Transaktion (die Regeln sind dort schon geprüft).
     */
    void automatischGenehmigen(Antrag antrag) {
        fachdatenUebernehmen(antrag, antrag.getAntragstellerId());
        entscheiden(antrag, Antragsstatus.GENEHMIGT, antrag.getAntragstellerId(), "Automatisch genehmigt");
    }

    /**
     * Lädt den Antrag gesperrt und prüft Rolle, Hinweis, Zuständigkeit und Status. Durch die Sperre kann ihn
     * niemand gleichzeitig entscheiden.
     */
    private Antrag offenerZustaendigerAntrag(long entscheiderId, Rolle rolle, long antragId, String hinweis) {
        AntragRechte.pruefeProjektleitung(rolle);
        AntragRegelnService.pruefeTextlaenge(hinweis, "Der Entscheidungshinweis");
        // Zuerst sperren, dann den Status prüfen: Ein zweiter gleichzeitiger Aufruf wartet und sieht danach,
        // dass der Antrag schon entschieden ist (keine doppelte Entscheidung, FA-M5-16).
        Antrag antrag = repository.findeZumAendern(antragId)
                .filter(gefunden -> Antragstyp.von(gefunden) != null)
                .orElseThrow(() -> new NichtGefundenException("Der Antrag wurde nicht gefunden."));
        // Zuständig ist nur die Vorgesetzte des Antragstellers, nie die Person selbst.
        if (antrag.getAntragstellerId() == entscheiderId) {
            throw new ZugriffVerweigertException("Eigene Anträge können Sie nicht selbst entscheiden.");
        }
        if (!regeln.istZustaendig(entscheiderId, antrag.getAntragstellerId())) {
            throw new ZugriffVerweigertException("Sie sind für diesen Antrag nicht zuständig.");
        }
        if (antrag.getStatus() == Antragsstatus.ZURUECKGEZOGEN) {
            throw new FachlicheException("Der Antrag wurde zurückgezogen und kann nicht mehr entschieden werden.");
        }
        if (antrag.getStatus() != Antragsstatus.OFFEN) {
            throw new FachlicheException("Der Antrag wurde bereits entschieden.");
        }
        return antrag;
    }

    /**
     * Ändert die Fachdaten in M2 passend zum Antragstyp: Abwesenheit anlegen (bei einer Änderung vorher die alte
     * aufheben), Buchung korrigieren oder bei einem Storno die Abwesenheit aufheben.
     */
    private void fachdatenUebernehmen(Antrag antrag, long entscheiderId) {
        if (antrag instanceof Abwesenheitsantrag abwesenheit) {
            if (abwesenheit.getBezugsantragId() != null) {
                abwesenheitAufheben(abwesenheit.getBezugsantragId());
            }
            abwesenheitsUebernahme.uebernehmen(abwesenheit.getId(), abwesenheit.getAntragstellerId(),
                    abwesenheit.getArt(), abwesenheit.getVon(), abwesenheit.getBis());
        } else if (antrag instanceof Zeitkorrekturantrag korrektur) {
            buchungsAenderung.aendern(korrektur.getZeiteintragId(), korrektur.getNeuerBeginn(),
                    korrektur.getNeuesEnde(), korrektur.getNeuerStandort(), korrektur.getNeuesProjektId(),
                    AenderungsArt.KORREKTUR, entscheiderId, korrektur.getBegruendung());
        } else if (antrag instanceof Stornoantrag) {
            abwesenheitAufheben(antrag.getBezugsantragId());
        }
    }

    /** Hebt die Abwesenheit eines genehmigten Antrags in M2 auf (Änderung oder Storno, FA-M5-15). */
    private void abwesenheitAufheben(long bezugsantragId) {
        long abwesenheitId = abwesenheitsUebernahme.abwesenheitZuAntrag(bezugsantragId).orElseThrow(
                () -> new FachlicheException("Die genehmigte Abwesenheit wurde in der Zeiterfassung nicht gefunden."));
        abwesenheitsUebernahme.aufheben(abwesenheitId);
    }

    /** Speichert Status, Entscheider, Zeitpunkt und den optionalen Hinweis. */
    private void entscheiden(Antrag antrag, Antragsstatus status, long entscheiderId, String hinweis) {
        antrag.setStatus(status);
        antrag.setEntscheiderId(entscheiderId);
        antrag.setEntschiedenAm(clock.instant());
        antrag.setEntscheidungshinweis(hinweis == null || hinweis.isBlank() ? null : hinweis.strip());
    }
}
