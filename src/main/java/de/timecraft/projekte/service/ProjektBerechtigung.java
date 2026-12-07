package de.timecraft.projekte.service;

import de.timecraft.benutzer.api.Rolle;
import de.timecraft.geruest.common.NichtAngemeldetException;
import de.timecraft.geruest.common.ZugriffVerweigertException;
import de.timecraft.projekte.model.Projekt;
import org.springframework.stereotype.Component;

/**
 * Die Rechteregeln von Modul M3 an einer Stelle gesammelt.
 * <p>
 * Jede Methode prüft eine Regel und wirft bei einem Verstoß eine Ausnahme mit einer deutschen
 * Meldung. Hält die Person die Regel ein, passiert nichts und der Service macht weiter.
 * <p>
 * Die Person kommt als Parameter (Mitarbeiter-ID und Rolle), so wie im Gerüst vorgegeben.
 * Eine Rolle null bedeutet: Es ist niemand angemeldet.
 *
 * @author Tim Stukenbröker
 */
@Component
public class ProjektBerechtigung {

    /** Ohne Anmeldung darf niemand etwas. */
    public void pruefeAngemeldet(Rolle rolle) {
        if (rolle == null) {
            throw new NichtAngemeldetException("Bitte melden Sie sich an.");
        }
    }

    /** Nur der Admin darf Projekte anlegen, ändern (Name, Termine, Projektleitung), archivieren und reaktivieren. */
    public void pruefeAdmin(Rolle rolle) {
        pruefeAngemeldet(rolle);
        if (rolle != Rolle.ADMIN) {
            throw new ZugriffVerweigertException("Nur Administratoren dürfen diese Aktion ausführen.");
        }
    }

    /**
     * Hat die Person die Rechte der verantwortlichen Projektleitung für dieses Projekt? Das ist der
     * Schlüssel für Zuordnen, Entfernen, Beschreibung ändern und die volle Team-Ansicht. Es gibt zwei Wege:
     * <ul>
     *   <li>Die Geschäftsführung (GF) hat diese Rechte bei jedem Projekt.</li>
     *   <li>Eine Projektleitung hat sie nur, wenn sie im Projekt als Projektleitung eingetragen ist.</li>
     * </ul>
     * Ein Admin, ein Mitarbeiter und die Projektleitung eines anderen Projekts haben sie nie.
     */
    public boolean istVerantwortlicheProjektleitung(long mitarbeiterId, Rolle rolle, Projekt projekt) {
        return rolle == Rolle.GF
                || rolle == Rolle.PROJEKTLEITUNG && projekt.getProjektleitungId() == mitarbeiterId;
    }

    /** Wie {@link #istVerantwortlicheProjektleitung}, wirft aber eine Ausnahme, wenn die Person die Rechte nicht hat. */
    public void pruefeVerantwortlicheProjektleitung(long mitarbeiterId, Rolle rolle, Projekt projekt) {
        pruefeAngemeldet(rolle);
        if (!istVerantwortlicheProjektleitung(mitarbeiterId, rolle, projekt)) {
            throw new ZugriffVerweigertException("Nur die verantwortliche Projektleitung dieses Projekts darf diese Aktion ausführen.");
        }
    }
}
