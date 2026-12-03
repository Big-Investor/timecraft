package de.timecraft.material.view;

import de.timecraft.benutzer.api.Rolle;
import de.timecraft.geruest.common.AktuelleSitzung;
import de.timecraft.geruest.common.Meldungen;
import de.timecraft.geruest.layout.HauptLayout;
import de.timecraft.material.model.Kostendeckung;
import de.timecraft.material.model.Kostenuebersicht;
import de.timecraft.material.model.Material;
import de.timecraft.material.service.AnpassungsantragService;
import de.timecraft.material.service.AntragZurPruefung;
import de.timecraft.material.service.HistorienEintrag;
import de.timecraft.material.service.Kalkulationszeile;
import de.timecraft.material.service.KostenService;
import de.timecraft.material.service.MaterialService;
import de.timecraft.material.service.MaterialrueckmeldungService;
import de.timecraft.material.service.Projektkopf;
import de.timecraft.material.service.RechnungService;
import de.timecraft.material.service.Vorkalkulation;
import de.timecraft.material.service.VorkalkulationService;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.grid.ColumnTextAlign;
import com.vaadin.flow.component.grid.FooterRow;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.Anchor;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.orderedlayout.FlexComponent;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.textfield.BigDecimalField;
import com.vaadin.flow.function.ValueProvider;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.BeforeEnterObserver;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.router.RouterLink;
import com.vaadin.flow.server.streams.DownloadHandler;
import com.vaadin.flow.server.streams.DownloadResponse;
import jakarta.annotation.security.RolesAllowed;
import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.util.List;

/**
 * Materialplanung &amp; Vorkalkulation eines Projekts (Mockup "Material · Materialplanung &amp; Vorkalkulation"):
 * Warnbanner offener Mehrbedarf, Materialtabelle mit Vorkalkulation, Position hinzufuegen, Auftragskosten
 * mit Angebotspreis und Unterdeckungswarnung, Projekthistorie. M3 verlinkt diese Route aus dem Projektdetail.
 *
 * @author Tharsan Arumuganathar
 */
@Route(value = MaterialbedarfView.ROUTE, layout = HauptLayout.class)
@PageTitle("Materialplanung & Vorkalkulation")
@RolesAllowed({"PROJEKTLEITUNG", "GF", "ADMIN"})
public class MaterialbedarfView extends Div implements BeforeEnterObserver {

    static final String PARAMETER = "projektId";
    static final String ROUTE = "projekt/:" + PARAMETER + "/material";

    private final VorkalkulationService vorkalkulationService;
    private final KostenService kostenService;
    private final AnpassungsantragService antragService;
    private final MaterialService materialService;
    private final RechnungService rechnungService;
    private final MaterialrueckmeldungService rueckmeldungService;
    private final AktuelleSitzung sitzung;
    private long projektId;

    /**
     * @param vorkalkulationService Planung und Vorkalkulation
     * @param kostenService Auftragskosten und Angebotspreis
     * @param antragService Mehrbedarfe und Historie
     * @param materialService Katalog fuer neue Positionen
     * @param sitzung angemeldete Person
     * @param rechnungService PDF-Rechnung
     * @param rueckmeldungService zurueckgemeldeter Materialverbrauch
     */
    public MaterialbedarfView(VorkalkulationService vorkalkulationService, KostenService kostenService,
            AnpassungsantragService antragService, MaterialService materialService, AktuelleSitzung sitzung,
            RechnungService rechnungService, MaterialrueckmeldungService rueckmeldungService) {
        this.vorkalkulationService = vorkalkulationService;
        this.rechnungService = rechnungService;
        this.rueckmeldungService = rueckmeldungService;
        this.kostenService = kostenService;
        this.antragService = antragService;
        this.materialService = materialService;
        this.sitzung = sitzung;
        getStyle().set("display", "flex").set("flex-direction", "column").set("gap", "1rem").set("padding", "1.5rem");
    }

    @Override
    public void beforeEnter(BeforeEnterEvent ereignis) {
        projektId = ereignis.getRouteParameters().getLong(PARAMETER).orElse(-1L);
        laden();
    }

    private long id() {
        return sitzung.mitarbeiterId();
    }

    private void laden() {
        removeAll();
        try {
            Projektkopf projekt = vorkalkulationService.projektkopf(id(), sitzung.rolle(), projektId);
            add(pfad(projekt));
            List<AntragZurPruefung> offene = antragService.offeneAntraege(id(), sitzung.rolle(), projektId);
            if (!offene.isEmpty()) {
                add(banner(offene, projekt.verantwortlich()));
            }
            Div rechts = new Div(auftragskosten(projekt), verbrauch(), historie());
            rechts.getStyle().set("display", "flex").set("flex-direction", "column").set("gap", "1rem")
                    .set("flex", "0 0 18rem").set("min-width", "0");
            HorizontalLayout spalten = new HorizontalLayout(materialtabelle(projekt), rechts);
            spalten.setWidthFull();
            spalten.setAlignItems(FlexComponent.Alignment.START);
            add(spalten);
        } catch (RuntimeException fehler) {
            Meldungen.fehler(fehler);
        }
    }

    private Component pfad(Projektkopf projekt) {
        Div pfad = new Div(new RouterLink(projekt.name(), MaterialUebersichtView.class), new Span(" / Materialplanung"));
        pfad.getStyle().set("font-size", "var(--lumo-font-size-s)").set("color", "var(--tc-text-gedaempft)");
        return pfad;
    }

    private Component banner(List<AntragZurPruefung> offene, boolean darfEntscheiden) {
        AntragZurPruefung erster = offene.get(0);
        Span anzahl = new Span(offene.size() == 1 ? "1 offener Mehrbedarf: " : offene.size() + " offene Mehrbedarfe: ");
        anzahl.getStyle().set("font-weight", "700");
        Span text = new Span(erster.antragsteller() + " · " + erster.bezeichnung() + " +"
                + Formate.menge(erster.zusatzmenge(), erster.einheit()) + (offene.size() > 1 ? " und weitere" : ""));
        Div banner = new Div(new Span(anzahl, text));
        if (darfEntscheiden) {
            Button pruefen = new Button("Jetzt prüfen", ereignis -> new AntragPruefenDialog(offene,
                    this::freigeben, this::ablehnen).open());
            pruefen.addThemeVariants(ButtonVariant.LUMO_TERTIARY_INLINE);
            pruefen.getStyle().set("color", "var(--tc-fehler-text)").set("font-weight", "700")
                    .set("text-decoration", "underline");
            banner.add(pruefen);
        }
        banner.getStyle().set("display", "flex").set("justify-content", "space-between").set("align-items", "center")
                .set("padding", "0.75rem 1rem").set("border-radius", "var(--lumo-border-radius-m)")
                .set("background", "var(--tc-fehler-hintergrund)").set("border", "1px solid var(--tc-fehler-rahmen)")
                .set("color", "var(--tc-fehler-text)");
        return banner;
    }

    private Component materialtabelle(Projektkopf projekt) {
        Vorkalkulation kalkulation = vorkalkulationService.vorkalkulation(id(), sitzung.rolle(), projektId);
        Grid<Kalkulationszeile> tabelle = new Grid<>();
        Grid.Column<Kalkulationszeile> material = tabelle.addComponentColumn(this::materialzelle)
                .setHeader("Material").setFlexGrow(1).setWidth("9rem");
        zahlenspalte(tabelle, "Soll-Menge", "5.5rem", z -> Formate.menge(z.sollMenge(), z.einheit()));
        zahlenspalte(tabelle, "EK / Einh.", "5.3rem", z -> Formate.euro(z.einkaufspreis()));
        zahlenspalte(tabelle, "VK / Einh.", "5.6rem", z -> Formate.euro(z.verkaufspreis()));
        Grid.Column<Kalkulationszeile> kosten = zahlenspalte(tabelle, "Kosten (EK)", "6rem",
                z -> Formate.euro(z.kosten()));
        Grid.Column<Kalkulationszeile> verkauf = zahlenspalte(tabelle, "Verkauf (VK)", "6rem",
                z -> Formate.euro(z.verkauf()));
        Grid.Column<Kalkulationszeile> db = zahlenspalte(tabelle, "DB", "5.9rem",
                z -> Formate.euro(z.deckungsbeitrag()));
        tabelle.setItems(kalkulation.zeilen());
        tabelle.setAllRowsVisible(true);
        FooterRow summe = tabelle.appendFooterRow();
        summe.getCell(material).setText("Summe Material");
        summe.getCell(kosten).setText(Formate.euro(kalkulation.summeKosten()));
        summe.getCell(verkauf).setText(Formate.euro(kalkulation.summeVerkauf()));
        summe.getCell(db).setText(Formate.euro(kalkulation.summeDeckungsbeitrag()));

        tabelle.getStyle().set("margin-top", "0").set("font-size", "var(--lumo-font-size-s)");
        Div karte = new Div(tabelle);
        karte.addClassName("karte");
        karte.getStyle().set("flex", "1 1 auto").set("min-width", "0").set("margin", "0").set("padding", "0 0 1rem");
        if (projekt.darfPlanen()) {
            karte.add(positionHinzufuegen());
        } else if (!projekt.aktiv()) {
            Paragraph hinweis = new Paragraph("Das Projekt ist abgeschlossen. Es können keine Positionen mehr hinzugefügt werden.");
            hinweis.getStyle().set("padding", "1rem 1rem 0");
            karte.add(hinweis);
        }
        return karte;
    }

    /** Rechtsbuendige Spalte; der Kopf darf wie im Mockup umbrechen. */
    private static Grid.Column<Kalkulationszeile> zahlenspalte(Grid<Kalkulationszeile> tabelle, String titel,
            String breite, ValueProvider<Kalkulationszeile, String> wert) {
        Span kopf = new Span(titel);
        kopf.getStyle().set("white-space", "normal").set("line-height", "1.2");
        return tabelle.addColumn(wert).setHeader(kopf).setTextAlign(ColumnTextAlign.END).setWidth(breite)
                .setFlexGrow(0);
    }

    private Component materialzelle(Kalkulationszeile zeile) {
        Span name = new Span(zeile.bezeichnung());
        name.getStyle().set("font-weight", "600").set("white-space", "normal");
        Span nummer = new Span(zeile.artikelnummer());
        nummer.getStyle().set("font-size", "var(--lumo-font-size-s)").set("color", "var(--tc-text-gedaempft)");
        Div zelle = new Div(name, nummer);
        zelle.getStyle().set("display", "flex").set("flex-direction", "column");
        return zelle;
    }

    private Component positionHinzufuegen() {
        ComboBox<Material> katalog = new ComboBox<>("Material aus Katalog");
        katalog.setItems(materialService.aktive(sitzung.rolle()));
        katalog.setItemLabelGenerator(m -> m.getArtikelnummer() + " · " + m.getBezeichnung()
                + " (" + m.getEinheit().kuerzel() + ")");
        katalog.setWidth("22rem");
        BigDecimalField menge = new BigDecimalField("Soll-Menge");
        Button hinzufuegen = new Button("Position hinzufügen", ereignis -> {
            Material gewaehlt = katalog.getValue();
            if (gewaehlt == null) {
                katalog.setInvalid(true);
                katalog.setErrorMessage("Bitte wählen Sie ein Material.");
                return;
            }
            ausfuehren(() -> vorkalkulationService.positionHinzufuegen(id(), sitzung.rolle(), projektId,
                    gewaehlt.getId(), menge.getValue()), "Position hinzugefügt.");
        });
        hinzufuegen.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        HorizontalLayout zeile = new HorizontalLayout(katalog, menge, hinzufuegen);
        zeile.setAlignItems(FlexComponent.Alignment.BASELINE);
        zeile.getStyle().set("margin", "1rem 1rem 0");
        return zeile;
    }

    private Component auftragskosten(Projektkopf projekt) {
        Kostenuebersicht kosten = kostenService.kosten(id(), sitzung.rolle(), projektId);
        Div karte = new Div(new H3("Auftragskosten"),
                zeile("Material (EK)", Formate.euro(kosten.materialkosten())),
                zeile("Personal (" + Formate.stunden(kosten.personalMinuten()) + ")", Formate.euro(kosten.personalkosten())));
        Div gesamt = zeile("Gesamtkosten", Formate.euro(kosten.gesamtkosten()));
        gesamt.getStyle().set("font-weight", "700").set("border-top", "1px solid var(--tc-rahmen)")
                .set("padding-top", "0.5rem");
        karte.add(gesamt);
        karte.add(projekt.darfPlanen() ? angebotspreisFeld(kosten.angebotspreis())
                : zeile("Angebotspreis (netto)", kosten.angebotspreis() == null ? "fehlt" : Formate.euro(kosten.angebotspreis())));
        karte.add(deckung(kosten));
        if (!kosten.ohneStundensatz().isEmpty()) {
            Paragraph hinweis = new Paragraph("Stundensatz fehlt für: " + String.join(", ", kosten.ohneStundensatz())
                    + " (mit 0 € gerechnet).");
            hinweis.getStyle().set("font-size", "var(--lumo-font-size-s)").set("color", "var(--tc-fehler-text)");
            karte.add(hinweis);
        }
        karte.add(rechnungLink());
        karte.addClassName("karte");
        karte.getStyle().set("margin", "0");
        return karte;
    }

    /** PDF wird erst beim Klick erzeugt (FA-M4-K1); die Rechte prueft der Service. */
    private Component rechnungLink() {
        long mitarbeiterId = id();
        Rolle rolle = sitzung.rolle();
        long projekt = projektId;
        Anchor link = new Anchor(DownloadHandler.fromInputStream(ereignis -> {
            byte[] pdf = rechnungService.pdf(mitarbeiterId, rolle, projekt);
            return new DownloadResponse(new ByteArrayInputStream(pdf), "Rechnung-Projekt-" + projekt + ".pdf",
                    "application/pdf", pdf.length);
        }), "Rechnung als PDF");
        link.getStyle().set("display", "block").set("margin-top", "0.75rem");
        return link;
    }

    private Component verbrauch() {
        Div karte = new Div(new H3("Rückgemeldeter Verbrauch"));
        karte.addClassName("karte");
        karte.getStyle().set("margin", "0");
        List<MaterialrueckmeldungService.Verbrauch> verbrauch = rueckmeldungService.verbrauch(id(), sitzung.rolle(),
                projektId);
        if (verbrauch.isEmpty()) {
            karte.add(new Paragraph("Noch keine Rückmeldungen."));
        }
        for (MaterialrueckmeldungService.Verbrauch eintrag : verbrauch) {
            karte.add(zeile(eintrag.bezeichnung(), Formate.menge(eintrag.verbraucht(), eintrag.einheit())
                    + " von " + Formate.menge(eintrag.sollMenge(), eintrag.einheit())));
        }
        return karte;
    }

    private Component angebotspreisFeld(BigDecimal angebotspreis) {
        BigDecimalField feld = new BigDecimalField("Angebotspreis (netto)");
        feld.setValue(angebotspreis);
        feld.getStyle().set("flex", "1").set("min-width", "0");
        Button speichern = new Button("Übernehmen", ereignis -> ausfuehren(() -> kostenService.setzeAngebotspreis(id(),
                sitzung.rolle(), projektId, feld.getValue()), "Angebotspreis gespeichert."));
        HorizontalLayout zeile = new HorizontalLayout(feld, speichern);
        zeile.setAlignItems(FlexComponent.Alignment.BASELINE);
        zeile.setWidthFull();
        return zeile;
    }

    private Component deckung(Kostenuebersicht kosten) {
        String text;
        String hintergrund;
        String farbe;
        if (kosten.kostendeckung() == Kostendeckung.GEDECKT) {
            text = "Kosten gedeckt";
            hintergrund = "var(--lumo-success-color-10pct)";
            farbe = "var(--lumo-success-text-color)";
        } else if (kosten.kostendeckung() == Kostendeckung.UNTERDECKUNG) {
            text = "Unterdeckung";
            hintergrund = "var(--lumo-error-color-10pct)";
            farbe = "var(--lumo-error-text-color)";
        } else {
            text = "Angebotspreis fehlt";
            hintergrund = "var(--lumo-contrast-5pct)";
            farbe = "var(--tc-text-gedaempft)";
        }
        Span wert = new Span(kosten.differenz() == null ? "" : Formate.euroMitVorzeichen(kosten.differenz()));
        wert.getStyle().set("font-size", "var(--lumo-font-size-xl)").set("font-weight", "700");
        Div box = new Div(new Span(text), wert);
        box.getStyle().set("display", "flex").set("justify-content", "space-between").set("align-items", "center")
                .set("margin-top", "0.75rem").set("padding", "0.75rem").set("border-radius", "var(--lumo-border-radius-m)")
                .set("background", hintergrund).set("color", farbe).set("font-weight", "600");
        return box;
    }

    private Component historie() {
        Div karte = new Div(new H3("Projekthistorie Material"));
        karte.addClassName("karte");
        karte.getStyle().set("margin", "0");
        List<HistorienEintrag> eintraege = antragService.projekthistorie(id(), sitzung.rolle(), projektId);
        if (eintraege.isEmpty()) {
            karte.add(new Paragraph("Noch keine Einträge."));
        }
        for (HistorienEintrag eintrag : eintraege) {
            Span tag = new Span(Formate.tagMonat(eintrag.zeitpunkt()) + " ");
            tag.getStyle().set("font-weight", "700");
            Paragraph absatz = new Paragraph(tag, new Span(historientext(eintrag)));
            absatz.getStyle().set("font-size", "var(--lumo-font-size-s)").set("margin", "0.5rem 0");
            karte.add(absatz);
        }
        return karte;
    }

    /** Text wie im Mockup, z. B. "Materialplanung angelegt (5 Positionen) · Lena Schröder". */
    private static String historientext(HistorienEintrag eintrag) {
        String positionen = eintrag.anzahl() + (eintrag.anzahl() == 1 ? " Position" : " Positionen");
        String einzeln = eintrag.bezeichnung() + " " + Formate.menge(eintrag.menge(), eintrag.einheit());
        return switch (eintrag.art()) {
            case ANGELEGT -> "Materialplanung angelegt (" + positionen + ") · " + eintrag.person();
            case EINGEPLANT -> (eintrag.anzahl() == 1 ? einzeln : positionen) + " eingeplant · " + eintrag.person();
            case GENEHMIGT -> eintrag.bezeichnung() + " +" + Formate.menge(eintrag.menge(), eintrag.einheit())
                    + " genehmigt · „" + eintrag.begruendung() + "“ · " + eintrag.person();
        };
    }

    private static Div zeile(String bezeichnung, String wert) {
        Div zeile = new Div(new Span(bezeichnung), new Span(wert));
        zeile.getStyle().set("display", "flex").set("justify-content", "space-between").set("gap", "1rem")
                .set("padding", "0.25rem 0");
        return zeile;
    }

    private boolean freigeben(long antragId) {
        return ausfuehren(() -> antragService.freigeben(id(), sitzung.rolle(), antragId), "Mehrbedarf freigegeben.");
    }

    private boolean ablehnen(long antragId, String kommentar) {
        return ausfuehren(() -> antragService.ablehnen(id(), sitzung.rolle(), antragId, kommentar),
                "Mehrbedarf abgelehnt.");
    }

    private boolean ausfuehren(Runnable aktion, String erfolg) {
        try {
            aktion.run();
            Meldungen.erfolg(erfolg);
            laden();
            return true;
        } catch (RuntimeException fehler) {
            Meldungen.fehler(fehler);
            return false;
        }
    }
}
