package de.timecraft.benutzer.service;

import de.timecraft.benutzer.api.Rolle;
import de.timecraft.geruest.common.NichtAngemeldetException;
import de.timecraft.geruest.common.ZugriffVerweigertException;

/**
 * Prüft die Rolle der angemeldeten Person (QA-A-01). Die Services rufen diese Methoden am Anfang
 * jeder Funktion auf, damit die Rechte auch ohne Oberfläche gelten.
 * Eine Rolle {@code null} heißt: niemand ist angemeldet.
 *
 * @author Leon-Selim Kannenberg
 */
final class Rechte {

    static final String NICHT_ANGEMELDET = "Bitte melden Sie sich an.";
    static final String NUR_ADMIN = "Diese Funktion ist nur für die Verwaltung (Admin) freigegeben.";
    static final String NUR_LEITUNG_UND_ADMIN =
            "Diese Funktion ist nur für Projektleitung, Geschäftsführung und Verwaltung (Admin) freigegeben.";

    /** Kein Objekt nötig, die Klasse hat nur statische Methoden. */
    private Rechte() {
    }

    /** Nur der Admin darf weiter. */
    static void nurAdmin(Rolle rolle) {
        angemeldet(rolle);
        if (rolle != Rolle.ADMIN) {
            throw new ZugriffVerweigertException(NUR_ADMIN);
        }
    }

    /** Projektleitung, Geschäftsführung und Admin dürfen weiter, ein Mitarbeiter nicht. */
    static void projektleitungOderAdmin(Rolle rolle) {
        angemeldet(rolle);
        if (rolle == Rolle.MITARBEITER) {
            throw new ZugriffVerweigertException(NUR_LEITUNG_UND_ADMIN);
        }
    }

    /** Wirft eine Fachausnahme, wenn niemand angemeldet ist. */
    private static void angemeldet(Rolle rolle) {
        if (rolle == null) {
            throw new NichtAngemeldetException(NICHT_ANGEMELDET);
        }
    }
}
