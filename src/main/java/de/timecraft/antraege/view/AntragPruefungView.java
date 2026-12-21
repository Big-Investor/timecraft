package de.timecraft.antraege.view;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.datepicker.DatePicker;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.grid.GridVariant;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.orderedlayout.FlexComponent;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.select.Select;
import com.vaadin.flow.component.textfield.TextArea;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import de.timecraft.antraege.model.Abwesenheitsantrag;
import de.timecraft.antraege.model.Antragsstatus;
import de.timecraft.antraege.model.Antragstyp;
import de.timecraft.antraege.model.Zeitkorrekturantrag;
import de.timecraft.antraege.service.AntragAnsicht;
import de.timecraft.antraege.service.AntragFilter;
import de.timecraft.antraege.service.AntragService;
import de.timecraft.antraege.service.EntscheidungService;
import de.timecraft.antraege.service.Pruefeintrag;
import de.timecraft.benutzer.api.MitarbeiterInfo;
import de.timecraft.geruest.common.AktuelleSitzung;
import de.timecraft.geruest.common.Meldungen;
import de.timecraft.geruest.layout.HauptLayout;
import de.timecraft.material.api.MaterialantragInfo;
import de.timecraft.zeiterfassung.api.BuchungInfo;
import jakarta.annotation.security.RolesAllowed;
import java.util.ArrayList;
import java.util.List;

/**
 * Seite „Anträge prüfen“ nach Mockup „M5 · Anträge prüfen (Leitung)“ (FA-M5-10 bis FA-M5-12).
 * <p>
 * Oben stehen die Filter, links die Liste der zuständigen Anträge, rechts die Details mit allen
 * Prüfdaten. Entschieden wird in zwei Klicks: Antrag anklicken, dann „Genehmigen“ oder „Ablehnen“.
 * <p>
 * Die Liste enthält auch die Materialanpassungsanträge aus M4, damit die Projektleitung alle Anträge an
 * einer Stelle entscheidet. Sie werden über die Schnittstelle von M4 entschieden; dort ist bei einer
 * Ablehnung ein Kommentar Pflicht.
 *
 * @author Alper Sayar
 */
@Route(value = "antraege/pruefen", layout = HauptLayout.class)
@PageTitle("Anträge prüfen")
@RolesAllowed({"PROJEKTLEITUNG", "GF"})
public class AntragPruefungView extends VerticalLayout {

    /** Eine Zeile der Vergleichstabelle einer Zeitkorrektur. */
    private record Vergleich(String feld, String bisher, String gewuenscht) {
    }

    private final AntragService antragService;
    private final EntscheidungService entscheidungService;
    private final AktuelleSitzung sitzung;

    private final Select<Antragstyp> typ = new Select<>();
    private final Select<Antragsstatus> status = new Select<>();
    private final Select<MitarbeiterInfo> mitarbeiter = new Select<>();
    private final DatePicker von = Datumsfelder.datum("Zeitraum von");
    private final DatePicker bis = Datumsfelder.datum("bis");
    private final Grid<Pruefeintrag> liste = new Grid<>();
    private final Div details = new Div();

    public AntragPruefungView(AntragService antragService, EntscheidungService entscheidungService,
            AktuelleSitzung sitzung) {
        this.antragService = antragService;
        this.entscheidungService = entscheidungService;
        this.sitzung = sitzung;
        filterEinrichten();
        liste.addComponentColumn(this::listeneintrag);
        liste.addThemeVariants(GridVariant.LUMO_NO_BORDER, GridVariant.LUMO_WRAP_CELL_CONTENT);
        liste.asSingleSelect().addValueChangeListener(ereignis -> detailsZeigen(ereignis.getValue()));
        liste.setWidth("40%");
        details.addClassName("karte");
        details.setWidth("60%");
        details.setVisible(false);
        HorizontalLayout inhalt = new HorizontalLayout(liste, details);
        inhalt.setWidthFull();
        inhalt.setAlignItems(FlexComponent.Alignment.START);
        HorizontalLayout filter = new HorizontalLayout(typ, status, mitarbeiter, von, bis);
        filter.setAlignItems(FlexComponent.Alignment.BASELINE);
        add(filter, inhalt);
        aktualisieren(null);
    }

    /** Auswahllisten für Typ, Status und Mitarbeiter; jede Änderung lädt die Liste neu. Vorausgewählt ist „offen“. */
    private void filterEinrichten() {
        typ.setLabel("Typ");
        typ.setItems(Antragstyp.values());
        typ.setEmptySelectionAllowed(true);
        typ.setEmptySelectionCaption("Alle Typen");
        typ.setItemLabelGenerator(eintrag -> eintrag == null ? "Alle Typen" : eintrag.bezeichnung());
        status.setLabel("Status");
        status.setItems(Antragsstatus.values());
        status.setEmptySelectionAllowed(true);
        status.setEmptySelectionCaption("Alle");
        status.setItemLabelGenerator(eintrag -> eintrag == null ? "Alle" : statusname(eintrag));
        status.setValue(Antragsstatus.OFFEN);
        mitarbeiter.setLabel("Mitarbeiter");
        mitarbeiter.setEmptySelectionAllowed(true);
        mitarbeiter.setEmptySelectionCaption("Alle");
        mitarbeiter.setItemLabelGenerator(person -> person == null ? "Alle" : person.name());
        try {
            mitarbeiter.setItems(antragService.zugeordneteMitarbeiter(sitzung.mitarbeiterId(), sitzung.rolle()));
        } catch (RuntimeException fehler) {
            Meldungen.fehler(fehler);
        }
        typ.addValueChangeListener(ereignis -> aktualisieren(null));
        status.addValueChangeListener(ereignis -> aktualisieren(null));
        mitarbeiter.addValueChangeListener(ereignis -> aktualisieren(null));
        von.addValueChangeListener(ereignis -> aktualisieren(null));
        bis.addValueChangeListener(ereignis -> aktualisieren(null));
    }

    /** Lädt die gefilterte Liste neu. Ist {@code auswahl} gesetzt, bleibt dieser Antrag ausgewählt. */
    private void aktualisieren(Long auswahl) {
        try {
            MitarbeiterInfo person = mitarbeiter.getValue();
            List<Pruefeintrag> antraege = antragService.pruefliste(sitzung.mitarbeiterId(), sitzung.rolle(),
                    new AntragFilter(typ.getValue(), status.getValue(), person == null ? null : person.mitarbeiterId(),
                            von.getValue(), bis.getValue()));
            liste.setItems(antraege);
            antraege.stream().filter(eintrag -> auswahl != null && eintrag.antragId() == auswahl).findFirst()
                    .ifPresentOrElse(liste::select, () -> detailsZeigen(null));
        } catch (RuntimeException fehler) {
            Meldungen.fehler(fehler);
        }
    }

    /** Ein Eintrag der linken Liste: Typ, Datum, Antragsteller und Zeitraum, bei Bedarf der Hinweis zum Team. */
    private Component listeneintrag(Pruefeintrag eintrag) {
        if (eintrag.istMaterial()) {
            return materialListeneintrag(eintrag);
        }
        AntragAnsicht ansicht = eintrag.antrag();
        Span titel = new Span(ansicht.typ() == Antragstyp.KRANKHEIT ? "Krankmeldung" : ansicht.typ().bezeichnung());
        titel.getStyle().set("font-weight", "700");
        Span eingereicht = new Span(AntragTexte.tag(ansicht.antrag().getEingereichtAm()).format(AntragTexte.TAG_MONAT));
        HorizontalLayout kopf = new HorizontalLayout(titel, eingereicht);
        kopf.setWidthFull();
        kopf.setJustifyContentMode(FlexComponent.JustifyContentMode.BETWEEN);
        String zeitraum = AntragTexte.zeitraum(ansicht.antrag(), ansicht.bezugsantrag());
        String zeile = ansicht.antragstellerName() + " · "
                + (ansicht.typ() == Antragstyp.ZEITKORREKTUR ? "Buchung " + zeitraum : zeitraum);
        if (ansicht.urlaubstage() != null) {
            zeile += " (" + ansicht.urlaubstage() + " Tage)";
        }
        Div inhalt = new Div(kopf, new Div(new Span(zeile)));
        if (ansicht.abwesendImTeam() != null && ansicht.abwesendImTeam() > 0) {
            Span team = new Span(teamhinweis(ansicht));
            team.getElement().getThemeList().add("badge warning small");
            inhalt.add(new Div(team));
        }
        return inhalt;
    }

    /**
     * Rechte Seite mit allen Prüfdaten. Offene Anträge bekommen das Hinweisfeld und die Knöpfe, entschiedene
     * zeigen die Entscheidung.
     */
    private void detailsZeigen(Pruefeintrag eintrag) {
        details.removeAll();
        details.setVisible(eintrag != null);
        if (eintrag == null) {
            return;
        }
        if (eintrag.istMaterial()) {
            materialDetailsZeigen(eintrag);
            return;
        }
        AntragAnsicht ansicht = eintrag.antrag();
        H3 titel = new H3(ansicht.typ().bezeichnung() + " · " + ansicht.antragstellerName());
        HorizontalLayout kopf = new HorizontalLayout(titel, AntragTexte.statusKennzeichen(ansicht, false));
        kopf.setWidthFull();
        kopf.setJustifyContentMode(FlexComponent.JustifyContentMode.BETWEEN);
        Span unterzeile = new Span("Antrag A-" + ansicht.antrag().getId() + " · eingereicht "
                + AntragTexte.datumUhrzeit(ansicht.antrag().getEingereichtAm()));
        details.add(kopf, unterzeile, pruefdaten(ansicht));
        if (ansicht.antrag().getBegruendung() != null) {
            details.add(new Div(new Span("Begründung: " + ansicht.antrag().getBegruendung())));
        }
        // Offene Anträge lassen sich entscheiden, bei entschiedenen steht, wer wann was entschieden hat.
        if (ansicht.antrag().getStatus() == Antragsstatus.OFFEN) {
            details.add(entscheidungsbereich(ansicht));
        } else if (ansicht.entscheiderName() != null) {
            String text = "Entschieden von " + ansicht.entscheiderName() + " am "
                    + AntragTexte.datumUhrzeit(ansicht.antrag().getEntschiedenAm());
            String hinweis = ansicht.antrag().getEntscheidungshinweis();
            details.add(new Div(new Span(hinweis == null ? text : text + ": „" + hinweis + "“")));
        }
    }

    /** Typabhängige Prüfdaten (US-M5-05: "Typabhängige Prüfdaten werden angezeigt"). */
    private Component pruefdaten(AntragAnsicht ansicht) {
        if (ansicht.antrag() instanceof Zeitkorrekturantrag korrektur) {
            return vergleichstabelle(korrektur, ansicht);
        }
        List<Vergleich> zeilen = new ArrayList<>();
        if (ansicht.antrag() instanceof Abwesenheitsantrag abwesenheit) {
            if (abwesenheit.getUrlaubsart() != null) {
                zeilen.add(new Vergleich("Urlaubsart", abwesenheit.getUrlaubsart().bezeichnung(), ""));
            }
            zeilen.add(new Vergleich("Zeitraum", abwesenheit.getVon().format(AntragTexte.DATUM) + " – "
                    + abwesenheit.getBis().format(AntragTexte.DATUM), ""));
        }
        if (ansicht.urlaubstage() != null) {
            zeilen.add(new Vergleich("Urlaubstage", String.valueOf(ansicht.urlaubstage()), ""));
        }
        if (ansicht.teamgroesse() != null) {
            zeilen.add(new Vergleich("Team", teamhinweis(ansicht), ""));
        }
        if (ansicht.sondergenehmigung()) {
            zeilen.add(new Vergleich("Hinweis", "Sondergenehmigung: unbezahlter Urlaub", ""));
        }
        if (ansicht.bezugsantrag() != null) {
            String art = ansicht.typ() == Antragstyp.STORNO ? "Storniert" : "Ändert";
            zeilen.add(new Vergleich(art, "Antrag A-" + ansicht.bezugsantrag().getId() + " · "
                    + AntragTexte.zeitraum(ansicht.bezugsantrag(), null), ""));
        }
        Grid<Vergleich> tabelle = new Grid<>();
        tabelle.addColumn(Vergleich::feld).setHeader("Feld");
        tabelle.addColumn(Vergleich::bisher).setHeader("Angabe").setFlexGrow(2);
        tabelle.setItems(zeilen);
        tabelle.setAllRowsVisible(true);
        return tabelle;
    }

    /** Tabelle „Bisher – Gewünscht“ einer Zeitkorrektur wie im Mockup. */
    private Grid<Vergleich> vergleichstabelle(Zeitkorrekturantrag korrektur, AntragAnsicht ansicht) {
        BuchungInfo buchung = ansicht.buchung();
        List<Vergleich> zeilen = List.of(
                new Vergleich("Datum", AntragTexte.tag(korrektur.getAlterBeginn()).format(AntragTexte.WOCHENTAG_DATUM),
                        AntragTexte.tag(korrektur.getNeuerBeginn()).format(AntragTexte.WOCHENTAG_DATUM)),
                new Vergleich("Beginn", AntragTexte.uhrzeit(korrektur.getAlterBeginn()),
                        AntragTexte.uhrzeit(korrektur.getNeuerBeginn())),
                new Vergleich("Ende", AntragTexte.uhrzeit(korrektur.getAltesEnde()),
                        AntragTexte.uhrzeit(korrektur.getNeuesEnde())),
                new Vergleich("Standort", AntragTexte.standort(korrektur.getAlterStandort()),
                        AntragTexte.standort(korrektur.getNeuerStandort())),
                new Vergleich("Projekt", ansicht.bisherigesProjekt() == null ? "–" : ansicht.bisherigesProjekt(),
                        ansicht.gewuenschtesProjekt()),
                new Vergleich("Netto", buchung == null ? "–" : AntragTexte.dauer(buchung.nettoMinuten()),
                        AntragTexte.dauer(ansicht.gewuenschteNettoMinuten())));
        Grid<Vergleich> tabelle = new Grid<>();
        tabelle.addColumn(Vergleich::feld).setHeader("Feld");
        tabelle.addColumn(Vergleich::bisher).setHeader("Bisher");
        tabelle.addColumn(Vergleich::gewuenscht).setHeader("Gewünscht");
        tabelle.setItems(zeilen);
        tabelle.setAllRowsVisible(true);
        return tabelle;
    }

    /** Hinweisfeld und die Knöpfe „Ablehnen“ und „Genehmigen“. */
    private Component entscheidungsbereich(AntragAnsicht ansicht) {
        TextArea hinweis = new TextArea("Entscheidungshinweis (optional)");
        hinweis.setPlaceholder("z. B. Grund für eine Ablehnung");
        hinweis.setMaxLength(255);
        hinweis.setWidthFull();
        long antragId = ansicht.antrag().getId();
        Button ablehnen = new Button("Ablehnen", ereignis -> entscheiden(antragId, false, hinweis.getValue()));
        ablehnen.addThemeVariants(ButtonVariant.LUMO_ERROR);
        Button genehmigen = new Button("Genehmigen", ereignis -> entscheiden(antragId, true, hinweis.getValue()));
        genehmigen.addThemeVariants(ButtonVariant.LUMO_PRIMARY, ButtonVariant.LUMO_SUCCESS);
        HorizontalLayout knoepfe = new HorizontalLayout(ablehnen, genehmigen);
        knoepfe.setWidthFull();
        knoepfe.setJustifyContentMode(FlexComponent.JustifyContentMode.END);
        return new Div(hinweis, knoepfe);
    }

    /** Genehmigt oder lehnt ab und lädt die Liste neu; der Antrag bleibt ausgewählt. */
    private void entscheiden(long antragId, boolean genehmigt, String hinweis) {
        try {
            if (genehmigt) {
                entscheidungService.genehmigen(sitzung.mitarbeiterId(), sitzung.rolle(), antragId, hinweis);
                Meldungen.erfolg("Der Antrag wurde genehmigt.");
            } else {
                entscheidungService.ablehnen(sitzung.mitarbeiterId(), sitzung.rolle(), antragId, hinweis);
                Meldungen.erfolg("Der Antrag wurde abgelehnt.");
            }
            aktualisieren(antragId);
        } catch (RuntimeException fehler) {
            Meldungen.fehler(fehler);
        }
    }

    // ---------- Materialanpassungsanträge aus M4 ----------

    /** Listeneintrag eines Materialantrags: Antragsteller, Projekt und zusätzliche Menge. */
    private Component materialListeneintrag(Pruefeintrag eintrag) {
        MaterialantragInfo material = eintrag.material();
        Span titel = new Span(Antragstyp.MATERIALANPASSUNG.bezeichnung());
        titel.getStyle().set("font-weight", "700");
        Span eingereicht = new Span(AntragTexte.tag(material.eingereichtAm()).format(AntragTexte.TAG_MONAT));
        HorizontalLayout kopf = new HorizontalLayout(titel, eingereicht);
        kopf.setWidthFull();
        kopf.setJustifyContentMode(FlexComponent.JustifyContentMode.BETWEEN);
        String zeile = eintrag.antragstellerName() + " · " + material.projektname() + " · +"
                + AntragTexte.menge(material.zusatzmenge(), material.einheit()) + " " + material.material();
        return new Div(kopf, new Div(new Span(zeile)));
    }

    /** Prüfdaten eines Materialantrags: Mengen vorher und nachher, Kostendifferenz und Begründung. */
    private void materialDetailsZeigen(Pruefeintrag eintrag) {
        MaterialantragInfo material = eintrag.material();
        H3 titel = new H3(Antragstyp.MATERIALANPASSUNG.bezeichnung() + " · " + eintrag.antragstellerName());
        HorizontalLayout kopf = new HorizontalLayout(titel,
                AntragTexte.statusKennzeichen(material.status(), statusname(material.status())));
        kopf.setWidthFull();
        kopf.setJustifyContentMode(FlexComponent.JustifyContentMode.BETWEEN);
        Span unterzeile = new Span("Antrag A-" + material.antragId() + " · eingereicht "
                + AntragTexte.datumUhrzeit(material.eingereichtAm()));
        List<Vergleich> zeilen = List.of(
                new Vergleich("Projekt", material.projektname(), ""),
                new Vergleich("Material", material.material(), ""),
                new Vergleich("Soll-Menge bisher", AntragTexte.menge(material.alteMenge(), material.einheit()), ""),
                new Vergleich("Zusätzlich", AntragTexte.menge(material.zusatzmenge(), material.einheit()), ""),
                new Vergleich("Soll-Menge neu", AntragTexte.menge(material.neueMenge(), material.einheit()), ""),
                new Vergleich("Kostendifferenz", AntragTexte.euro(material.kostendifferenz()), ""));
        Grid<Vergleich> tabelle = new Grid<>();
        tabelle.addColumn(Vergleich::feld).setHeader("Feld");
        tabelle.addColumn(Vergleich::bisher).setHeader("Angabe").setFlexGrow(2);
        tabelle.setItems(zeilen);
        tabelle.setAllRowsVisible(true);
        details.add(kopf, unterzeile, tabelle);
        if (material.begruendung() != null) {
            details.add(new Div(new Span("Begründung: " + material.begruendung())));
        }
        if (material.status() == Antragsstatus.OFFEN) {
            details.add(materialEntscheidungsbereich(material.antragId()));
        } else if (eintrag.entscheiderName() != null && material.entschiedenAm() != null) {
            String text = "Entschieden von " + eintrag.entscheiderName() + " am "
                    + AntragTexte.datumUhrzeit(material.entschiedenAm());
            String hinweis = material.entscheidungshinweis();
            details.add(new Div(new Span(hinweis == null ? text : text + ": „" + hinweis + "“")));
        }
    }

    /** Bei Materialanträgen verlangt M4 für die Ablehnung einen Kommentar. */
    private Component materialEntscheidungsbereich(long antragId) {
        TextArea kommentar = new TextArea("Entscheidungshinweis (Pflicht bei Ablehnung)");
        kommentar.setPlaceholder("z. B. Grund für eine Ablehnung");
        kommentar.setMaxLength(255);
        kommentar.setWidthFull();
        Button ablehnen = new Button("Ablehnen", ereignis -> materialEntscheiden(antragId, false, kommentar.getValue()));
        ablehnen.addThemeVariants(ButtonVariant.LUMO_ERROR);
        Button genehmigen = new Button("Genehmigen", ereignis -> materialEntscheiden(antragId, true, null));
        genehmigen.addThemeVariants(ButtonVariant.LUMO_PRIMARY, ButtonVariant.LUMO_SUCCESS);
        HorizontalLayout knoepfe = new HorizontalLayout(ablehnen, genehmigen);
        knoepfe.setWidthFull();
        knoepfe.setJustifyContentMode(FlexComponent.JustifyContentMode.END);
        return new Div(kommentar, knoepfe);
    }

    /** Entscheidet einen Materialantrag über die Schnittstelle von M4 und lädt die Liste neu. */
    private void materialEntscheiden(long antragId, boolean genehmigt, String kommentar) {
        try {
            if (genehmigt) {
                entscheidungService.materialGenehmigen(sitzung.mitarbeiterId(), sitzung.rolle(), antragId);
                Meldungen.erfolg("Der Materialantrag wurde genehmigt.");
            } else {
                entscheidungService.materialAblehnen(sitzung.mitarbeiterId(), sitzung.rolle(), antragId, kommentar);
                Meldungen.erfolg("Der Materialantrag wurde abgelehnt.");
            }
            aktualisieren(antragId);
        } catch (RuntimeException fehler) {
            Meldungen.fehler(fehler);
        }
    }

    /** Satz wie im Mockup: wie viele Teammitglieder im Zeitraum schon abwesend sind. */
    private static String teamhinweis(AntragAnsicht ansicht) {
        return "Im Zeitraum sind bereits " + ansicht.abwesendImTeam() + " von " + ansicht.teamgroesse()
                + " Teammitgliedern abwesend.";
    }

    /** Status in Kleinbuchstaben für Filter und Kennzeichen. */
    private static String statusname(Antragsstatus status) {
        return switch (status) {
            case OFFEN -> "offen";
            case GENEHMIGT -> "genehmigt";
            case ABGELEHNT -> "abgelehnt";
            case ZURUECKGEZOGEN -> "zurückgezogen";
        };
    }
}
