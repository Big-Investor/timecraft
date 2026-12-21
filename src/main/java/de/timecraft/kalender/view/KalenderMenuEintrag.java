package de.timecraft.kalender.view;

import de.timecraft.benutzer.api.Rolle;
import de.timecraft.geruest.layout.MenuEintrag;
import java.util.Set;
import org.springframework.stereotype.Component;

/**
 * Menuepunkt „Kalender“ fuer alle Rollen (FA-M6-01), Gruppe Zeit, im Mockup nach „Zeitkonto“.
 *
 * @author Bennet Antonio Brinkmeier
 */
@Component
public class KalenderMenuEintrag implements MenuEintrag {

    /** Text des Menuepunkts. */
    @Override
    public String bezeichnung() {
        return "Kalender";
    }

    /** Seite, die der Menuepunkt oeffnet. */
    @Override
    public String route() {
        return KalenderView.ROUTE;
    }

    /** Den Kalender sieht jede angemeldete Rolle, jeweils mit den eigenen Buchungen. */
    @Override
    public Set<Rolle> erlaubteRollen() {
        return Set.of(Rolle.values());
    }

    /** Platz im Menue, so dass der Kalender wie im Mockup nach „Zeitkonto“ steht. */
    @Override
    public int reihenfolge() {
        return 130;
    }
}
