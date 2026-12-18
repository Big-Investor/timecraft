package de.timecraft.geruest.config;

import com.vaadin.flow.server.CustomizedSystemMessages;
import com.vaadin.flow.server.ServiceInitEvent;
import com.vaadin.flow.server.VaadinServiceInitListener;
import org.springframework.stereotype.Component;

/**
 * Vaadins Meldungen "Session Expired" und "Internal error" sind sonst englisch.
 * Setzt außerdem {@link FehlerAlsMeldung} als Fehlerbehandlung jeder Sitzung.
 * Die Sitzung endet nach 30 Minuten (application.properties), die Meldung kann also in der Vorführung kommen.
 *
 * @author Tim Stukenbröker
 */
@Component
public class DeutscheSystemmeldungen implements VaadinServiceInitListener {

    @Override
    public void serviceInit(ServiceInitEvent ereignis) {
        ereignis.getSource().addSessionInitListener(sitzung -> sitzung.getSession().setErrorHandler(new FehlerAlsMeldung()));
        ereignis.getSource().setSystemMessagesProvider(info -> {
            CustomizedSystemMessages meldungen = new CustomizedSystemMessages();
            meldungen.setSessionExpiredCaption("Sitzung abgelaufen");
            meldungen.setSessionExpiredMessage("Sie waren zu lange inaktiv. Klicken Sie hier oder drücken Sie Esc und melden Sie sich neu an.");
            meldungen.setInternalErrorCaption("Fehler");
            meldungen.setInternalErrorMessage("Es ist ein unerwarteter Fehler aufgetreten. Klicken Sie hier oder drücken Sie Esc, um fortzufahren.");
            meldungen.setCookiesDisabledCaption("Cookies sind deaktiviert");
            meldungen.setCookiesDisabledMessage("Bitte aktivieren Sie Cookies im Browser und laden Sie die Seite neu.");
            return meldungen;
        });
    }
}
