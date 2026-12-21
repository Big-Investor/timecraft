package de.timecraft.benutzer.fake;

import de.timecraft.benutzer.service.EinmalpasswortMail;
import de.timecraft.benutzer.service.MailService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

/**
 * Mail-Versand für den lokalen Start im Profil {@code fake} (Teamentscheidung).
 * <p>
 * Es wird keine E-Mail verschickt, sondern die Mail mit dem Einmalpasswort ins Log geschrieben. So lässt
 * sich das Zurücksetzen eines Passworts ohne Mailserver ausprobieren: Das Einmalpasswort steht im Log,
 * und die Oberfläche zeigt eine simulierte Zustellung an.
 *
 * @author Alper Sayar
 */
@Service
@Profile("fake")
public class LogMailService implements MailService {

    static final String RUECKMELDUNG = "E-Mail wurde zugestellt.";

    private static final Logger LOG = LoggerFactory.getLogger(LogMailService.class);

    /** Schreibt die Mail nur ins Log und meldet eine simulierte Zustellung zurück (Profil {@code fake}). */
    @Override
    public String senden(EinmalpasswortMail mail) {
        LOG.info("Testbetrieb, keine echte E-Mail. An: {} | Betreff: {}\n{}",
                mail.empfaenger(), mail.betreff(), mail.text());
        return RUECKMELDUNG;
    }
}
