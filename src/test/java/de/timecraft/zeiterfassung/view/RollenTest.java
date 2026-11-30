package de.timecraft.zeiterfassung.view;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;

import de.timecraft.benutzer.api.Rolle;
import jakarta.annotation.security.PermitAll;
import jakarta.annotation.security.RolesAllowed;

/**
 * Menue und Route lassen dieselben Rollen zu (FA-M2-28). Die Rechte selbst prueft der Service.
 *
 * @author Noah Cipa
 */
class RollenTest {

    private static final String[] ZEITERFASSUNG = { "MITARBEITER", "PROJEKTLEITUNG", "GF" };

    private static String[] rollen(Class<?> view) {
        return view.getAnnotation(RolesAllowed.class).value();
    }

    @Test
    void zeitenZeitkontoUndAnwesenheitNichtFuerAdmins() {
        assertThat(rollen(MeineZeitenView.class)).containsExactly(ZEITERFASSUNG);
        assertThat(rollen(ZeitkontoView.class)).containsExactly(ZEITERFASSUNG);
        assertThat(rollen(AnwesenheitView.class)).containsExactly(ZEITERFASSUNG);
        assertThat(MenuEintraege.meineZeitenMenuEintrag().erlaubteRollen())
                .containsExactlyInAnyOrder(Rolle.MITARBEITER, Rolle.PROJEKTLEITUNG, Rolle.GF);
        assertThat(MenuEintraege.zeitkontoMenuEintrag().erlaubteRollen())
                .containsExactlyInAnyOrder(Rolle.MITARBEITER, Rolle.PROJEKTLEITUNG, Rolle.GF);
        assertThat(MenuEintraege.anwesenheitMenuEintrag().erlaubteRollen())
                .containsExactlyInAnyOrder(Rolle.MITARBEITER, Rolle.PROJEKTLEITUNG, Rolle.GF);
    }

    @Test
    void stempelnIstDieStartseite() {
        assertThat(StempelView.class.getAnnotation(Route.class).value()).isEmpty();
        assertThat(StempelView.class.getAnnotation(PageTitle.class).value()).isEqualTo("Start");
        assertThat(StempelView.class.isAnnotationPresent(PermitAll.class)).isTrue();
    }

    @Test
    void feiertagePflegenNurAdmins() {
        assertThat(rollen(FeiertagView.class)).containsExactly("ADMIN");
        assertThat(MenuEintraege.feiertagMenuEintrag().erlaubteRollen()).containsExactly(Rolle.ADMIN);
    }

    @Test
    void abwesenheitskalenderFuerAlleAngemeldeten() {
        assertThat(KalenderView.class.isAnnotationPresent(PermitAll.class)).isTrue();
        assertThat(MenuEintraege.abwesenheitMenuEintrag().erlaubteRollen()).containsExactlyInAnyOrder(Rolle.values());
    }
}
