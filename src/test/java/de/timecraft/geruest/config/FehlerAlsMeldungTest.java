package de.timecraft.geruest.config;

import static org.assertj.core.api.Assertions.assertThat;

import com.vaadin.flow.component.UI;
import com.vaadin.flow.server.ErrorEvent;
import com.vaadin.flow.server.VaadinSession;
import de.timecraft.geruest.common.FachlicheException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

/**
 * Eine nicht abgefangene Exception wird zur Benachrichtigung; ohne UI läuft Vaadins Standard weiter.
 *
 * @author Tim Stukenbröker
 */
class FehlerAlsMeldungTest {

    @AfterEach
    void aufraeumen() {
        UI.setCurrent(null);
    }

    @Test
    void runtimeExceptionMitUiWirdZurBenachrichtigung() {
        UI ui = new UI();
        ui.getInternals().setSession(Mockito.mock(VaadinSession.class));
        UI.setCurrent(ui);

        new FehlerAlsMeldung().error(new ErrorEvent(new FachlicheException("Das Datum liegt in der Vergangenheit.")));
        ui.getInternals().getStateTree().runExecutionsBeforeClientResponse();

        assertThat(ui.getElement().getChildren().map(kind -> kind.getTag())).contains("vaadin-notification");
    }

    @Test
    void ohneUiBleibtEsBeimStandard() {
        new FehlerAlsMeldung().error(new ErrorEvent(new IllegalStateException("ohne UI")));
    }
}
