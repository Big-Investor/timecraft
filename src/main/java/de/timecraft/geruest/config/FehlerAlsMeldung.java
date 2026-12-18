package de.timecraft.geruest.config;

import com.vaadin.flow.component.UI;
import com.vaadin.flow.server.DefaultErrorHandler;
import com.vaadin.flow.server.ErrorEvent;
import de.timecraft.geruest.common.Meldungen;

/**
 * Auffangnetz für Exceptions, die eine View nicht selbst abfängt (z. B. in einem Klick-Handler).
 * Vaadins Standard ersetzt dafür die ganze Seite durch die Fehlerseite, Eingaben gehen verloren.
 * Hier bleibt die Seite stehen und es erscheint dieselbe Benachrichtigung wie bei {@link Meldungen}.
 * Alles andere (keine UI, kein RuntimeException) macht weiter Vaadins Standard.
 *
 * @author Tim Stukenbröker
 */
public class FehlerAlsMeldung extends DefaultErrorHandler {

    @Override
    public void error(ErrorEvent ereignis) {
        if (ereignis.getThrowable() instanceof RuntimeException ausnahme && UI.getCurrent() != null) {
            Meldungen.fehler(ausnahme);
        } else {
            super.error(ereignis);
        }
    }
}
