package de.timecraft.geruest.layout;

import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.ErrorParameter;
import com.vaadin.flow.router.HasErrorParameter;
import de.timecraft.geruest.common.Meldungen;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Deutsche Fehlerseite, wenn beim Öffnen einer Seite eine Exception fliegt (Konstruktor, {@code beforeEnter}).
 * Statt Vaadins englischem "There was an exception while trying to navigate" erscheint derselbe Text
 * wie bei {@link Meldungen}: die Meldung der Fachfehler, sonst ein allgemeiner Hinweis ohne Technik.
 * {@link SeiteNichtGefunden} bleibt zuständig für unbekannte Adressen, weil Vaadin den genaueren Typ wählt.
 *
 * @author Tim Stukenbröker
 */
public class FehlerSeite extends Div implements HasErrorParameter<RuntimeException> {

    @Override
    public int setErrorParameter(BeforeEnterEvent ereignis, ErrorParameter<RuntimeException> parameter) {
        Button startseite = new Button("Zur Startseite", klick -> UI.getCurrent().navigate(""));
        add(new H2("Fehler"),
                new Paragraph(Meldungen.fehlertext(parameter.getException())),
                startseite);
        getStyle().set("padding", "var(--lumo-space-l)");
        return HttpServletResponse.SC_INTERNAL_SERVER_ERROR;
    }
}
