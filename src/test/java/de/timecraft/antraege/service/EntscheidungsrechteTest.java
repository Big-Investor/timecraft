package de.timecraft.antraege.service;

import static de.timecraft.antraege.Beispiele.ADMIN;
import static de.timecraft.antraege.Beispiele.JONAS;
import static de.timecraft.antraege.Beispiele.LENA;
import static de.timecraft.antraege.Beispiele.PETER;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.reset;

import de.timecraft.antraege.Beispiele;
import de.timecraft.antraege.M5Testumgebung;
import de.timecraft.antraege.model.Antragsstatus;
import de.timecraft.antraege.model.Urlaubsart;
import de.timecraft.antraege.repository.AntragRepository;
import de.timecraft.benutzer.api.MitarbeiterAuskunft;
import de.timecraft.benutzer.api.Rolle;
import de.timecraft.geruest.common.NichtAngemeldetException;
import de.timecraft.geruest.common.ZugriffVerweigertException;
import de.timecraft.zeiterfassung.api.AbwesenheitsArt;
import de.timecraft.zeiterfassung.api.AbwesenheitsUebernahme;
import java.time.LocalDate;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

/**
 * Äquivalenzklassentest zu QA-M5-03 (Rollentest): Wer darf den Urlaubsantrag von Jonas genehmigen
 * (FA-M5-19, QA-A-01)? Zuständig ist seine Vorgesetzte Lena. Die Rechte prüft der Service, auch ohne
 * Oberfläche. M1 und M2 sind Mockito-Mocks (siehe M5Testumgebung).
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
    private MitarbeiterAuskunft mitarbeiter;

    @Autowired
    private AbwesenheitsUebernahme abwesenheiten;

    @BeforeEach
    void auskuenfte() {
        reset(mitarbeiter, abwesenheiten);
        Beispiele.auskuenfte(mitarbeiter, abwesenheiten, 30);
    }

    @AfterEach
    void aufraeumen() {
        repository.deleteAll();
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
