package de.timecraft.benutzer.view;

import de.timecraft.benutzer.api.Rolle;
import de.timecraft.geruest.layout.MenuEintrag;
import java.util.Set;
import org.springframework.stereotype.Component;

/**
 * Menüpunkt „Mitarbeiter“ für Projektleitung, Geschäftsführung und Admin, erster Punkt der Gruppe
 * „Verwaltung“ (Mockup „Mitarbeiterliste“).
 *
 * @author Leon-Selim Kannenberg
 */
@Component
public class MitarbeiterMenuEintrag implements MenuEintrag {

    /** Text im Menü. */
    @Override
    public String bezeichnung() {
        return "Mitarbeiter";
    }

    /** Seite, die der Menüpunkt öffnet. */
    @Override
    public String route() {
        return "mitarbeiter";
    }

    /** Projektleitung, Geschäftsführung und Admin sehen den Menüpunkt. */
    @Override
    public Set<Rolle> erlaubteRollen() {
        return Set.of(Rolle.PROJEKTLEITUNG, Rolle.GF, Rolle.ADMIN);
    }

    /** Position im Menü. Das Layout sortiert die Menüpunkte nach dieser Zahl. */
    @Override
    public int reihenfolge() {
        return 300;
    }
}
