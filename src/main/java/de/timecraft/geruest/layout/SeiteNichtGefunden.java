package de.timecraft.geruest.layout;

import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.ErrorParameter;
import com.vaadin.flow.router.HasErrorParameter;
import com.vaadin.flow.router.NotFoundException;
import com.vaadin.flow.server.auth.AnonymousAllowed;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Deutsche Fehlerseite statt Vaadins englischem "Could not navigate to ...".
 * Vaadin behandelt einen verweigerten Zugriff wie eine unbekannte Adresse,
 * deshalb nennt der Text beide Möglichkeiten und verrät nicht, welche Seiten es gibt.
 * Ohne {@link HauptLayout}, weil das die angemeldete Person voraussetzt.
 *
 * @author Tim Stukenbröker
 */
@AnonymousAllowed
public class SeiteNichtGefunden extends Div implements HasErrorParameter<NotFoundException> {

    @Override
    public int setErrorParameter(BeforeEnterEvent ereignis, ErrorParameter<NotFoundException> parameter) {
        Button startseite = new Button("Zur Startseite", klick -> UI.getCurrent().navigate(""));
        add(new H2("Seite nicht verfügbar"),
                new Paragraph("Diese Seite gibt es nicht, oder Sie haben keine Berechtigung dafür."),
                startseite);
        getStyle().set("padding", "var(--lumo-space-l)");
        return HttpServletResponse.SC_NOT_FOUND;
    }
}
