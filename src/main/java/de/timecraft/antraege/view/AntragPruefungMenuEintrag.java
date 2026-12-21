package de.timecraft.antraege.view;

import de.timecraft.benutzer.api.Rolle;
import de.timecraft.geruest.layout.MenuEintrag;
import java.util.Set;
import org.springframework.stereotype.Component;

/**
 * Menüpunkt „Anträge prüfen“ für Projektleitung und Geschäftsführung (Gruppe ab 300).
 * <p>
 * Der Menüpunkt ist nur Anzeige; wer wirklich prüfen darf, entscheidet der Service.
 *
 * @author Alper Sayar
 */
@Component
public class AntragPruefungMenuEintrag implements MenuEintrag {

    @Override
    public String bezeichnung() {
        return "Anträge prüfen";
    }

    @Override
    public String route() {
        return "antraege/pruefen";
    }

    @Override
    public Set<Rolle> erlaubteRollen() {
        return Set.of(Rolle.PROJEKTLEITUNG, Rolle.GF);
    }

    @Override
    public int reihenfolge() {
        return 310;
    }
}
