package de.timecraft.benutzer.view;

import de.timecraft.benutzer.api.Rolle;
import de.timecraft.geruest.layout.MenuEintrag;
import java.util.Set;
import org.springframework.stereotype.Component;

/**
 * Menüpunkt „Passwort ändern“ für alle Rollen, als letzter Punkt der Gruppe „Verwaltung“
 * (Entscheidung Leon, 2026-11-15, da das Mockup dafür keinen Menüpunkt zeigt).
 *
 * @author Leon-Selim Kannenberg
 */
@Component
public class PasswortAendernMenuEintrag implements MenuEintrag {

    /** Text im Menü. */
    @Override
    public String bezeichnung() {
        return "Passwort ändern";
    }

    /** Seite, die der Menüpunkt öffnet. */
    @Override
    public String route() {
        return "passwort";
    }

    /** Alle Rollen sehen den Menüpunkt. */
    @Override
    public Set<Rolle> erlaubteRollen() {
        return Set.of(Rolle.values());
    }

    /** Position im Menü. Das Layout sortiert die Menüpunkte nach dieser Zahl. */
    @Override
    public int reihenfolge() {
        return 390;
    }
}
