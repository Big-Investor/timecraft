package de.timecraft.geruest.layout;

import com.vaadin.flow.component.applayout.AppLayout;
import com.vaadin.flow.component.applayout.DrawerToggle;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.router.AfterNavigationEvent;
import com.vaadin.flow.router.AfterNavigationObserver;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.spring.security.AuthenticationContext;
import de.timecraft.geruest.common.AktuelleSitzung;
import java.util.List;
import java.util.Locale;

/**
 * Rahmen aller Seiten: Seitenmenue links, Kopfzeile mit Seitentitel und angemeldeter Person.
 * Eine View benutzt ihn mit {@code @Route(value = "...", layout = HauptLayout.class)}.
 * Der Seitentitel der Kopfzeile kommt aus {@code @PageTitle} der View.
 *
 * @author Tim Stukenbröker
 */
public class HauptLayout extends AppLayout implements AfterNavigationObserver {

    private final List<MenuEintrag> eintraege;
    private final Span gruppe = new Span();
    private final H1 titel = new H1();

    public HauptLayout(AktuelleSitzung sitzung, AuthenticationContext anmeldung, List<MenuEintrag> eintraege) {
        this.eintraege = eintraege;
        setPrimarySection(Section.DRAWER);
        addToDrawer(seitenleiste(sitzung, anmeldung));
        addToNavbar(new DrawerToggle(), kopfzeile(sitzung));
    }

    @Override
    public void afterNavigation(AfterNavigationEvent ereignis) {
        String pfad = ereignis.getLocation().getPath();
        gruppe.setText(eintraege.stream()
                .filter(eintrag -> eintrag.route().equals(pfad))
                .map(eintrag -> SeitenMenue.gruppenname(eintrag.reihenfolge()))
                .findFirst()
                .orElse(""));
        titel.setText(seitentitel());
    }

    private String seitentitel() {
        PageTitle seitentitel = getContent().getClass().getAnnotation(PageTitle.class);
        return seitentitel == null ? "" : seitentitel.value();
    }

    private Div seitenleiste(AktuelleSitzung sitzung, AuthenticationContext anmeldung) {
        Span logo = new Span(VaadinIcon.CLOCK.create(), new Span("TimeCraft"));
        logo.addClassName("seitenleiste-logo");
        Button abmelden = new Button("Abmelden", ereignis -> anmeldung.logout());
        abmelden.addThemeVariants(ButtonVariant.LUMO_TERTIARY);
        abmelden.addClassName("seitenleiste-abmelden");

        Div leiste = new Div(logo, new SeitenMenue(sitzung.rolle(), eintraege), abmelden);
        leiste.addClassName("seitenleiste");
        return leiste;
    }

    private Div kopfzeile(AktuelleSitzung sitzung) {
        gruppe.addClassName("kopfzeile-gruppe");
        Div seite = new Div(gruppe, titel);
        seite.addClassName("kopfzeile-seite");

        String klarname = sitzung.name();
        Span initialen = new Span(initialen(klarname));
        initialen.addClassName("kopfzeile-initialen");
        Span name = new Span(klarname);
        name.addClassName("kopfzeile-name");
        Span rolle = new Span(Rollenanzeige.text(sitzung.rolle()));
        rolle.addClassName("kopfzeile-rolle");
        Div person = new Div(initialen, new Div(name, rolle));
        person.addClassName("kopfzeile-person");

        Div kopfzeile = new Div(seite, person);
        kopfzeile.addClassName("kopfzeile");
        return kopfzeile;
    }

    /**
     * Initialen fuer den Kreis in der Kopfzeile: "Paul Hartmann" ergibt "PH".
     * Besteht der Name nur aus einem Wort, zaehlen dessen erste zwei Buchstaben ("admin" ergibt "AD").
     */
    static String initialen(String name) {
        String[] teile = name.trim().split(" +");
        String ergebnis;
        if (teile.length >= 2) {
            String erster = teile[0];
            String letzter = teile[teile.length - 1];
            ergebnis = erster.substring(0, 1) + letzter.substring(0, 1);
        } else {
            ergebnis = teile[0].substring(0, Math.min(2, teile[0].length()));
        }
        return ergebnis.toUpperCase(Locale.GERMAN);
    }
}
