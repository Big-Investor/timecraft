package de.timecraft.antraege.service;

import de.timecraft.antraege.model.Abwesenheitsantrag;
import de.timecraft.antraege.model.Antrag;
import de.timecraft.antraege.model.Antragsstatus;
import de.timecraft.antraege.model.Stornoantrag;
import de.timecraft.antraege.model.Urlaubsart;
import de.timecraft.antraege.model.Zeitkorrekturantrag;
import de.timecraft.antraege.repository.AntragRepository;
import de.timecraft.benutzer.api.MitarbeiterAuskunft;
import de.timecraft.benutzer.api.MitarbeiterInfo;
import de.timecraft.benutzer.api.Rolle;
import de.timecraft.benutzer.api.UrlaubsDaten;
import de.timecraft.geruest.common.FachlicheException;
import de.timecraft.geruest.common.NichtGefundenException;
import de.timecraft.geruest.common.ZugriffVerweigertException;
import de.timecraft.projekte.api.ProjektAuskunft;
import de.timecraft.projekte.api.ProjektInfo;
import de.timecraft.zeiterfassung.api.AbwesenheitsArt;
import de.timecraft.zeiterfassung.api.AbwesenheitsUebernahme;
import de.timecraft.zeiterfassung.api.BuchungInfo;
import de.timecraft.zeiterfassung.api.BuchungsAuskunft;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;

/**
 * Fachregeln für Anträge (FA-M5-07): Pflichtfelder, Zeiträume, Überschneidungen und typabhängige Regeln.
 * <p>
 * Die Regeln laufen beim Erstellen, beim Bearbeiten und noch einmal vor der Genehmigung, weil sich
 * seitdem etwas geändert haben kann (z. B. eine neue Abwesenheit oder eine geänderte Buchung). Jeder
 * Verstoß ergibt eine Fachausnahme mit einer verständlichen deutschen Meldung; gespeichert wird hier
 * nichts (QA-M5-06).
 * <p>
 * Daten anderer Module (Personen, Buchungen, Abwesenheiten, Projekte) kommen nur über deren
 * Schnittstellen. Rollenrechte prüft der aufrufende Service, hier geht es um die fachliche Gültigkeit
 * und um die Frage, ob eine Buchung oder ein Bezugsantrag der Person gehört.
 *
 * @author Alper Sayar
 */
@Service
public class AntragRegelnService {

    public static final int MAX_TEXTLAENGE = 255;

    private static final List<Antragsstatus> OFFEN_ODER_GENEHMIGT =
            List.of(Antragsstatus.OFFEN, Antragsstatus.GENEHMIGT);

    private final AntragRepository repository;
    private final MitarbeiterAuskunft mitarbeiterAuskunft;
    private final BuchungsAuskunft buchungsAuskunft;
    private final AbwesenheitsUebernahme abwesenheitsUebernahme;
    private final ProjektAuskunft projektAuskunft;
    private final Clock clock;

    /** "@Lazy": Spring holt die Schnittstellen von M2 erst beim ersten Aufruf (wie M3 und M6). */
    public AntragRegelnService(AntragRepository repository, MitarbeiterAuskunft mitarbeiterAuskunft,
            @Lazy BuchungsAuskunft buchungsAuskunft, @Lazy AbwesenheitsUebernahme abwesenheitsUebernahme,
            ProjektAuskunft projektAuskunft, Clock clock) {
        this.repository = repository;
        this.mitarbeiterAuskunft = mitarbeiterAuskunft;
        this.buchungsAuskunft = buchungsAuskunft;
        this.abwesenheitsUebernahme = abwesenheitsUebernahme;
        this.projektAuskunft = projektAuskunft;
        this.clock = clock;
    }

    /**
     * Prüft einen Antrag vollständig; beim ersten Verstoß kommt eine Fachausnahme.
     * <p>
     * Zuerst gelten die gemeinsamen Regeln (Antragsteller, Länge der Begründung), danach die Regeln des
     * jeweiligen Typs. Anträge anderer Module prüft M5 nicht.
     */
    public void pruefe(Antrag antrag) {
        pruefeAntragsteller(antrag.getAntragstellerId());
        pruefeTextlaenge(antrag.getBegruendung(), "Die Begründung");
        if (antrag instanceof Abwesenheitsantrag abwesenheit) {
            pruefeAbwesenheit(abwesenheit);
        } else if (antrag instanceof Zeitkorrekturantrag zeitkorrektur) {
            pruefeZeitkorrektur(zeitkorrektur);
        } else if (antrag instanceof Stornoantrag storno) {
            pruefeStorno(storno);
        } else {
            throw new FachlicheException("Dieser Antragstyp wird hier nicht bearbeitet.");
        }
    }

    /**
     * Ist diese Person für die Anträge des Antragstellers zuständig?
     * <p>
     * Zuständig ist die Vorgesetzte des Antragstellers (Teamentscheidung): bei Mitarbeitern eine
     * Projektleitung, bei einer Projektleitung die Geschäftsführung.
     */
    public boolean istZustaendig(long entscheiderId, long antragstellerId) {
        return mitarbeiterAuskunft.finde(antragstellerId)
                .map(MitarbeiterInfo::vorgesetzterId)
                .filter(vorgesetzter -> vorgesetzter == entscheiderId)
                .isPresent();
    }

    /** Ein genehmigter Antrag ist abgelöst, wenn eine Änderung oder ein Storno dazu genehmigt wurde. */
    public boolean istAbgeloest(Antrag antrag) {
        return antrag.getId() != null && repository.findByBezugsantragId(antrag.getId()).stream()
                .anyMatch(folge -> folge.getStatus() == Antragsstatus.GENEHMIGT);
    }

    /** Buchung für eine Zeitkorrektur: muss existieren, dem Antragsteller gehören und abgeschlossen sein. */
    public BuchungInfo korrigierbareBuchung(long antragstellerId, Long zeiteintragId) {
        if (zeiteintragId == null) {
            throw new FachlicheException("Bitte wählen Sie die betroffene Buchung aus.");
        }
        BuchungInfo buchung = buchungsAuskunft.buchung(zeiteintragId)
                .orElseThrow(() -> new NichtGefundenException("Die Buchung wurde nicht gefunden."));
        if (buchung.mitarbeiterId() != antragstellerId) {
            throw new ZugriffVerweigertException("Sie können nur eigene Buchungen korrigieren lassen.");
        }
        if (buchung.laeuft()) {
            throw new FachlicheException("Laufende Buchungen können nicht korrigiert werden.");
        }
        return buchung;
    }

    /**
     * Resturlaub eines Jahres: Anspruch und Übertrag minus aller offenen und gültig genehmigten
     * Urlaube, die gegen den Anspruch zählen. Die Anträge mit den IDs in {@code ohneAntraege}
     * (der Antrag selbst und sein Bezugsantrag) werden nicht abgezogen.
     */
    public int resturlaub(long mitarbeiterId, int jahr, List<Long> ohneAntraege) {
        UrlaubsDaten daten = mitarbeiterAuskunft.urlaubsdaten(mitarbeiterId, jahr).orElseThrow(
                () -> new FachlicheException("Für " + jahr + " ist kein Urlaubsanspruch hinterlegt."));
        int rest = daten.anspruchTage() + daten.uebertragTage();
        LocalDate jahresbeginn = LocalDate.of(jahr, 1, 1);
        LocalDate jahresende = LocalDate.of(jahr, 12, 31);
        for (Abwesenheitsantrag urlaub : repository.findeAbwesenheiten(mitarbeiterId, OFFEN_ODER_GENEHMIGT,
                jahresbeginn, jahresende)) {
            // Offene Anträge zählen schon mit, damit nicht mehr Urlaub beantragt werden kann, als da ist.
            if (zaehltGegenAnspruch(urlaub) && !ohneAntraege.contains(urlaub.getId()) && !istAbgeloest(urlaub)) {
                rest -= urlaubstageImJahr(mitarbeiterId, urlaub.getVon(), urlaub.getBis(), jahr);
            }
        }
        return rest;
    }

    /** Urlaubstage des Zeitraums, die in das angegebene Jahr fallen (laut M2). */
    public int urlaubstageImJahr(long mitarbeiterId, LocalDate von, LocalDate bis, int jahr) {
        LocalDate anfang = von.getYear() < jahr ? LocalDate.of(jahr, 1, 1) : von;
        LocalDate ende = bis.getYear() > jahr ? LocalDate.of(jahr, 12, 31) : bis;
        if (ende.isBefore(anfang)) {
            return 0;
        }
        return abwesenheitsUebernahme.urlaubstage(mitarbeiterId, anfang, ende);
    }

    /** Erholungs- und Sonderurlaub zählen gegen den Anspruch, unbezahlter Urlaub nicht (Entscheidung Alper Sayar). */
    public static boolean zaehltGegenAnspruch(Abwesenheitsantrag antrag) {
        return antrag.getArt() == AbwesenheitsArt.URLAUB && antrag.getUrlaubsart() != Urlaubsart.UNBEZAHLTER_URLAUB;
    }

    /** IDs für {@link #resturlaub}: nur die vorhandenen (neue Anträge haben noch keine ID). */
    public static List<Long> ohneLeere(Long... antragIds) {
        return Stream.of(antragIds).filter(Objects::nonNull).toList();
    }

    /** Freitexte (Begründung, Hinweis) dürfen höchstens 255 Zeichen haben, so lang sind die Spalten in der Tabelle antrag. */
    public static void pruefeTextlaenge(String text, String feld) {
        if (text != null && text.length() > MAX_TEXTLAENGE) {
            throw new FachlicheException(feld + " darf höchstens " + MAX_TEXTLAENGE + " Zeichen lang sein.");
        }
    }

    // ---------- Abwesenheit ----------

    /**
     * Regeln für Urlaub, Krankheit und sonstige Abwesenheit: Pflichtfelder, Zeitraum, Bezug bei einer Änderung,
     * Überschneidungen und bei Urlaub die Urlaubstage.
     */
    private void pruefeAbwesenheit(Abwesenheitsantrag antrag) {
        // Pflichtfelder: Art, bei Urlaub die Urlaubsart, Beginn und Ende
        if (antrag.getArt() == null) {
            throw new FachlicheException("Bitte wählen Sie die Art der Abwesenheit.");
        }
        if (antrag.getArt() == AbwesenheitsArt.URLAUB && antrag.getUrlaubsart() == null) {
            throw new FachlicheException("Bitte wählen Sie die Urlaubsart.");
        }
        if (antrag.getArt() != AbwesenheitsArt.URLAUB && antrag.getUrlaubsart() != null) {
            throw new FachlicheException("Eine Urlaubsart gibt es nur bei Urlaub.");
        }
        if (antrag.getVon() == null || antrag.getBis() == null) {
            throw new FachlicheException("Bitte geben Sie Beginn und Ende des Zeitraums an.");
        }
        if (antrag.getBis().isBefore(antrag.getVon())) {
            throw new FachlicheException("Das Ende darf nicht vor dem Beginn liegen.");
        }
        // Bei einer Änderung: Der ursprüngliche Antrag muss genehmigt sein und dieselbe Art haben
        Abwesenheitsantrag bezug = null;
        if (antrag.getBezugsantragId() != null) {
            bezug = (Abwesenheitsantrag) genehmigterBezug(antrag, Abwesenheitsantrag.class,
                    "Eine Änderung muss denselben Antragstyp wie der ursprüngliche Antrag haben.");
            if (bezug.getArt() != antrag.getArt()) {
                throw new FachlicheException(
                        "Eine Änderung muss dieselbe Art der Abwesenheit wie der ursprüngliche Antrag haben.");
            }
        }
        // Überschneidungen mit eigenen Anträgen (M5) und mit eingetragenen Abwesenheiten (M2)
        pruefeEigeneUeberschneidung(antrag, bezug);
        pruefeUeberschneidungInZeiterfassung(antrag, bezug);
        if (antrag.getArt() == AbwesenheitsArt.URLAUB) {
            pruefeUrlaubstage(antrag, bezug);
        }
    }

    /**
     * Im Zeitraum darf es keinen anderen offenen oder genehmigten Abwesenheitsantrag der Person geben. Ausgenommen sind
     * der Antrag selbst, der geänderte Bezugsantrag und abgelöste (stornierte oder geänderte) Anträge.
     */
    private void pruefeEigeneUeberschneidung(Abwesenheitsantrag antrag, Abwesenheitsantrag bezug) {
        for (Abwesenheitsantrag anderer : repository.findeAbwesenheiten(antrag.getAntragstellerId(),
                OFFEN_ODER_GENEHMIGT, antrag.getVon(), antrag.getBis())) {
            if (!gleich(anderer, antrag) && !gleich(anderer, bezug) && !istAbgeloest(anderer)) {
                throw new FachlicheException("Der Zeitraum überschneidet sich mit einem anderen Antrag von Ihnen.");
            }
        }
    }

    /**
     * Fragt M2 nach bestehenden Abwesenheiten. Bei einer Änderung wird der Zeitraum des
     * Bezugsantrags ausgespart, weil dessen Abwesenheit durch die Änderung ersetzt wird.
     */
    private void pruefeUeberschneidungInZeiterfassung(Abwesenheitsantrag antrag, Abwesenheitsantrag bezug) {
        for (LocalDate[] teil : ohneZeitraum(antrag.getVon(), antrag.getBis(), bezug)) {
            if (abwesenheitsUebernahme.ueberschneidetAbwesenheit(antrag.getAntragstellerId(), teil[0], teil[1])) {
                throw new FachlicheException("Im Zeitraum ist bereits eine Abwesenheit eingetragen.");
            }
        }
    }

    /** Teilt [von, bis] in die Stücke vor und nach dem Zeitraum des Bezugsantrags. Ohne Bezug bleibt der ganze Zeitraum. */
    private static List<LocalDate[]> ohneZeitraum(LocalDate von, LocalDate bis, Abwesenheitsantrag bezug) {
        List<LocalDate[]> teile = new ArrayList<>();
        if (bezug == null) {
            teile.add(new LocalDate[] {von, bis});
            return teile;
        }
        if (von.isBefore(bezug.getVon())) {
            teile.add(new LocalDate[] {von, frueheres(bis, bezug.getVon().minusDays(1))});
        }
        if (bis.isAfter(bezug.getBis())) {
            teile.add(new LocalDate[] {spaeteres(von, bezug.getBis().plusDays(1)), bis});
        }
        return teile;
    }

    /**
     * Urlaub braucht mindestens einen Arbeitstag. Erholungs- und Sonderurlaub dürfen den Resturlaub nicht übersteigen;
     * über den Jahreswechsel zählt jedes Jahr für sich.
     */
    private void pruefeUrlaubstage(Abwesenheitsantrag antrag, Abwesenheitsantrag bezug) {
        long mitarbeiterId = antrag.getAntragstellerId();
        if (abwesenheitsUebernahme.urlaubstage(mitarbeiterId, antrag.getVon(), antrag.getBis()) == 0) {
            throw new FachlicheException("Im gewählten Zeitraum liegt kein Arbeitstag.");
        }
        if (!zaehltGegenAnspruch(antrag)) {
            return;
        }
        // Der Antrag selbst (beim Bearbeiten) und der geänderte Bezugsantrag dürfen nicht doppelt abgezogen werden.
        List<Long> ohneAntraege = ohneLeere(antrag.getId(), bezug == null ? null : bezug.getId());
        for (int jahr = antrag.getVon().getYear(); jahr <= antrag.getBis().getYear(); jahr++) {
            int rest = resturlaub(mitarbeiterId, jahr, ohneAntraege);
            int beantragt = urlaubstageImJahr(mitarbeiterId, antrag.getVon(), antrag.getBis(), jahr);
            if (beantragt > rest) {
                throw new FachlicheException("Der Urlaub übersteigt Ihren Resturlaub für " + jahr
                        + " (noch " + Math.max(rest, 0) + " Tage).");
            }
        }
    }

    // ---------- Zeitkorrektur ----------

    /**
     * Regeln für eine Zeitkorrektur: eigene abgeschlossene Buchung, vollständige neue Werte, mindestens eine Änderung,
     * Buchung seit dem Antrag unverändert, gültiges Zielprojekt, keine Überschneidung, höchstens ein offener Antrag.
     */
    private void pruefeZeitkorrektur(Zeitkorrekturantrag antrag) {
        long mitarbeiterId = antrag.getAntragstellerId();
        BuchungInfo buchung = korrigierbareBuchung(mitarbeiterId, antrag.getZeiteintragId());
        // Neue Werte: vollständig, Ende nach Beginn, nicht in der Zukunft
        if (antrag.getNeuerBeginn() == null || antrag.getNeuesEnde() == null || antrag.getNeuerStandort() == null) {
            throw new FachlicheException("Bitte geben Sie Beginn, Ende und Standort an.");
        }
        if (!antrag.getNeuesEnde().isAfter(antrag.getNeuerBeginn())) {
            throw new FachlicheException("Das Ende muss nach dem Beginn liegen.");
        }
        if (antrag.getNeuesEnde().isAfter(clock.instant())) {
            throw new FachlicheException("Die gewünschten Zeiten dürfen nicht in der Zukunft liegen.");
        }
        // Die alten Werte im Antrag müssen noch zur Buchung passen, sonst hat sie inzwischen jemand geändert.
        if (!buchung.beginn().equals(antrag.getAlterBeginn()) || !buchung.ende().equals(antrag.getAltesEnde())
                || buchung.standort() != antrag.getAlterStandort()) {
            throw new FachlicheException(
                    "Die Buchung wurde inzwischen geändert. Bitte ziehen Sie den Antrag zurück und stellen Sie ihn neu.");
        }
        // Ein Antrag ohne jede Änderung ergibt keinen Sinn (US-M5-04: mindestens ein Wert weicht ab).
        if (antrag.getNeuerBeginn().equals(buchung.beginn()) && antrag.getNeuesEnde().equals(buchung.ende())
                && antrag.getNeuerStandort() == buchung.standort()
                && Objects.equals(antrag.getNeuesProjektId(), buchung.projektId())) {
            throw new FachlicheException("Mindestens ein Wert muss sich von der Buchung unterscheiden.");
        }
        pruefeZielprojekt(mitarbeiterId, antrag.getNeuesProjektId(), buchung.projektId());
        pruefeUeberschneidungMitBuchungen(antrag);
        pruefeOffeneZeitkorrektur(antrag);
        // Bei einer Änderung muss der ursprüngliche Antrag dieselbe Buchung betreffen.
        if (antrag.getBezugsantragId() != null) {
            Zeitkorrekturantrag bezug = (Zeitkorrekturantrag) genehmigterBezug(antrag, Zeitkorrekturantrag.class,
                    "Eine Änderung muss denselben Antragstyp wie der ursprüngliche Antrag haben.");
            if (bezug.getZeiteintragId() != antrag.getZeiteintragId()) {
                throw new FachlicheException("Die Änderung muss dieselbe Buchung betreffen.");
            }
        }
    }

    /**
     * Ein neues Projekt muss aktiv und der Person zugeordnet sein. Bleibt das Projekt gleich oder fällt es weg,
     * gibt es nichts zu prüfen.
     */
    private void pruefeZielprojekt(long mitarbeiterId, Long neuesProjektId, Long bisherigesProjektId) {
        if (neuesProjektId == null || neuesProjektId.equals(bisherigesProjektId)) {
            return;
        }
        boolean aktiv = projektAuskunft.finde(neuesProjektId).map(ProjektInfo::aktiv).orElse(false);
        if (!aktiv) {
            throw new FachlicheException("Das gewünschte Projekt ist nicht aktiv.");
        }
        if (!projektAuskunft.istZugeordnet(mitarbeiterId, neuesProjektId)) {
            throw new FachlicheException("Sie sind dem gewünschten Projekt nicht zugeordnet.");
        }
    }

    /** Die gewünschte Zeit darf keine andere Buchung der Person überdecken; eine direkt anschließende Buchung ist erlaubt. */
    private void pruefeUeberschneidungMitBuchungen(Zeitkorrekturantrag antrag) {
        boolean ueberschneidung = buchungsAuskunft.buchungen(antrag.getAntragstellerId(), antrag.getNeuerBeginn(),
                antrag.getNeuesEnde()).stream()
                .filter(andere -> andere.zeiteintragId() != antrag.getZeiteintragId())
                .anyMatch(andere -> andere.beginn().isBefore(antrag.getNeuesEnde())
                        && (andere.laeuft() || andere.ende().isAfter(antrag.getNeuerBeginn())));
        if (ueberschneidung) {
            throw new FachlicheException("Die gewünschte Zeit überschneidet sich mit einer anderen Buchung.");
        }
    }

    /** Für eine Buchung gibt es höchstens einen offenen Antrag, sonst widersprechen sich die Wünsche. */
    private void pruefeOffeneZeitkorrektur(Zeitkorrekturantrag antrag) {
        boolean andererOffen = repository.findeZeitkorrekturen(antrag.getZeiteintragId(), Antragsstatus.OFFEN)
                .stream().anyMatch(anderer -> !gleich(anderer, antrag));
        if (andererOffen) {
            throw new FachlicheException("Für diese Buchung gibt es bereits einen offenen Antrag.");
        }
    }

    // ---------- Storno ----------

    /** Ein Storno braucht den genehmigten Abwesenheitsantrag, auf den es sich bezieht, und einen Grund. */
    private void pruefeStorno(Stornoantrag antrag) {
        if (antrag.getBezugsantragId() == null) {
            throw new FachlicheException("Bitte wählen Sie den Antrag aus, den Sie stornieren möchten.");
        }
        if (antrag.getBegruendung() == null || antrag.getBegruendung().isBlank()) {
            throw new FachlicheException("Bitte geben Sie einen Grund für die Stornierung an.");
        }
        genehmigterBezug(antrag, Abwesenheitsantrag.class, "Stornieren können Sie nur genehmigte Abwesenheiten.");
    }

    // ---------- gemeinsam ----------

    /**
     * Die Person muss bekannt sein und eine zuständige Stelle haben, sonst könnte niemand entscheiden.
     * Die Geschäftsführung braucht keine.
     */
    private void pruefeAntragsteller(long mitarbeiterId) {
        MitarbeiterInfo person = mitarbeiterAuskunft.finde(mitarbeiterId)
                .orElseThrow(() -> new FachlicheException("Der Antragsteller ist nicht bekannt."));
        if (person.vorgesetzterId() == null && person.rolle() != Rolle.GF) {
            String zustaendig = person.rolle() == Rolle.PROJEKTLEITUNG ? "Geschäftsführung" : "Projektleitung";
            throw new FachlicheException("Ihnen ist keine zuständige " + zustaendig + " zugeordnet. "
                    + "Bitte wenden Sie sich an die Verwaltung.");
        }
    }

    /**
     * Bezugsantrag einer Änderung oder eines Stornos: eigener, genehmigter Antrag des erwarteten
     * Typs, noch nicht abgelöst und ohne weiteren offenen Folgeantrag.
     */
    private Antrag genehmigterBezug(Antrag folge, Class<? extends Antrag> typ, String falscherTyp) {
        Antrag bezug = repository.findById(folge.getBezugsantragId())
                .orElseThrow(() -> new NichtGefundenException("Der ursprüngliche Antrag wurde nicht gefunden."));
        if (bezug.getAntragstellerId() != folge.getAntragstellerId()) {
            throw new ZugriffVerweigertException("Sie können nur eigene Anträge ändern oder stornieren.");
        }
        if (!typ.isInstance(bezug)) {
            throw new FachlicheException(falscherTyp);
        }
        if (bezug.getStatus() != Antragsstatus.GENEHMIGT) {
            throw new FachlicheException("Ändern oder stornieren können Sie nur genehmigte Anträge.");
        }
        // Zu einem Antrag gibt es höchstens eine Änderung oder ein Storno, sonst widersprechen sie sich.
        for (Antrag andereFolge : repository.findByBezugsantragId(bezug.getId())) {
            if (gleich(andereFolge, folge)) {
                continue;
            }
            if (andereFolge.getStatus() == Antragsstatus.GENEHMIGT) {
                throw new FachlicheException("Dieser Antrag wurde bereits geändert oder storniert.");
            }
            if (andereFolge.getStatus() == Antragsstatus.OFFEN) {
                throw new FachlicheException(
                        "Zu diesem Antrag gibt es bereits einen offenen Änderungs- oder Stornoantrag.");
            }
        }
        return bezug;
    }

    /** Sind beide derselbe gespeicherte Antrag? Ein neuer Antrag ohne ID ist mit keinem gleich. */
    private static boolean gleich(Antrag a, Antrag b) {
        return b != null && a.getId() != null && a.getId().equals(b.getId());
    }

    /** Das frühere der beiden Daten. */
    private static LocalDate frueheres(LocalDate a, LocalDate b) {
        return a.isBefore(b) ? a : b;
    }

    /** Das spätere der beiden Daten. */
    private static LocalDate spaeteres(LocalDate a, LocalDate b) {
        return a.isAfter(b) ? a : b;
    }
}
