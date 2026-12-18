package de.timecraft.geruest.layout;

import static org.assertj.core.api.Assertions.assertThat;

import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.router.ErrorParameter;
import de.timecraft.geruest.common.FachlicheException;
import org.junit.jupiter.api.Test;

/**
 * Die Fehlerseite zeigt die Meldung eines Fachfehlers, bei allem anderen nur den allgemeinen Hinweis.
 *
 * @author Tim Stukenbröker
 */
class FehlerSeiteTest {

    @Test
    void fachfehlerZeigtSeineMeldung() {
        assertThat(text(new FachlicheException("Das Datum liegt in der Vergangenheit."))).isEqualTo("Das Datum liegt in der Vergangenheit.");
    }

    @Test
    void unerwarteterFehlerZeigtKeineTechnik() {
        String text = text(new IllegalStateException("NullPointerException in Tabelle zeitbuchung"));

        assertThat(text).startsWith("Es ist ein unerwarteter Fehler").doesNotContain("Tabelle");
    }

    private static String text(RuntimeException ausnahme) {
        FehlerSeite seite = new FehlerSeite();
        int status = seite.setErrorParameter(null, new ErrorParameter<>(RuntimeException.class, ausnahme));

        assertThat(status).isEqualTo(500);
        return seite.getChildren().filter(Paragraph.class::isInstance).findFirst().orElseThrow()
                .getElement().getText();
    }
}
