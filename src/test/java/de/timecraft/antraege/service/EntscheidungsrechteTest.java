package de.timecraft.antraege.service;

import static de.timecraft.antraege.fake.FakeMitarbeiterAuskunft.ADMIN;
import static de.timecraft.antraege.fake.FakeMitarbeiterAuskunft.JONAS;
import static de.timecraft.antraege.fake.FakeMitarbeiterAuskunft.LENA;
import static de.timecraft.antraege.fake.FakeMitarbeiterAuskunft.PETER;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import de.timecraft.antraege.M5Testumgebung;
import de.timecraft.antraege.fake.FakeZeiterfassung;
import de.timecraft.antraege.model.Antragsstatus;
import de.timecraft.antraege.model.Urlaubsart;
import de.timecraft.antraege.repository.AntragRepository;
import de.timecraft.benutzer.api.Rolle;
import de.timecraft.geruest.common.NichtAngemeldetException;
import de.timecraft.geruest.common.ZugriffVerweigertException;
import de.timecraft.zeiterfassung.api.AbwesenheitsArt;
import java.time.LocalDate;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

/**
 * Äquivalenzklassentest: Wer darf den Urlaubsantrag von Jonas genehmigen (FA-M5-19, QA-M5-03, QA-A-01)?
 * Zuständig ist sein Vorgesetzter (Lena). Die Rechte prüft der Service, auch ohne Oberfläche.
 * <pre>
 * Person                                   Ergebnis
 * zuständige Projektleitung (Lena)         genehmigt
 * andere Projektleitung (Peter)            Zugriff verweigert, Antrag bleibt offen
 * Antragsteller selbst (Mitarbeiter Jonas) Zugriff verweigert, Antrag bleibt offen
 * Admin                                    Zugriff verweigert, Antrag bleibt offen
 * niemand angemeldet (Rolle fehlt)         nicht angemeldet, Antrag bleibt offen
 * </pre>
 *
 * @author Alper Sayar
 */
@SpringBootTest
@ActiveProfiles("test")
@Import(M5Testumgebung.class)
class EntscheidungsrechteTest {

    @Autowired
    private AntragService antraege;

    @Autowired
    private EntscheidungService entscheidung;

    @Autowired
    private AntragRepository repository;

    @Autowired
    private FakeZeiterfassung zeiterfassung;

    @AfterEach
    void aufraeumen() {
        repository.deleteAll();
        zeiterfassung.leeren();
    }

    @ParameterizedTest
    @CsvSource({
        LENA + ",  PROJEKTLEITUNG, GENEHMIGT",
        PETER + ", PROJEKTLEITUNG, ZUGRIFF_VERWEIGERT",
        JONAS + ", MITARBEITER,    ZUGRIFF_VERWEIGERT",
        ADMIN + ", ADMIN,          ZUGRIFF_VERWEIGERT",
        LENA + ",  ,               NICHT_ANGEMELDET"})
    void nurDieZustaendigeProjektleitungDarfGenehmigen(long entscheiderId, Rolle rolle, String erwartet) {
        long id = antraege.abwesenheitBeantragen(JONAS, Rolle.MITARBEITER, new AbwesenheitsDaten(
                AbwesenheitsArt.URLAUB, Urlaubsart.ERHOLUNGSURLAUB, LocalDate.of(2026, 12, 7),
                LocalDate.of(2026, 12, 11), null)).getId();

        switch (erwartet) {
            case "GENEHMIGT" -> entscheidung.genehmigen(entscheiderId, rolle, id, null);
            case "ZUGRIFF_VERWEIGERT" -> assertThrows(ZugriffVerweigertException.class,
                    () -> entscheidung.genehmigen(entscheiderId, rolle, id, null));
            default -> assertThrows(NichtAngemeldetException.class,
                    () -> entscheidung.genehmigen(entscheiderId, rolle, id, null));
        }

        Antragsstatus status = repository.findById(id).orElseThrow().getStatus();
        assertEquals("GENEHMIGT".equals(erwartet) ? Antragsstatus.GENEHMIGT : Antragsstatus.OFFEN, status);
    }
}
