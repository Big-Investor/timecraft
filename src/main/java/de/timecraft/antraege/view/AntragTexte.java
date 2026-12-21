package de.timecraft.antraege.view;

import com.vaadin.flow.component.html.Span;
import de.timecraft.antraege.model.Abwesenheitsantrag;
import de.timecraft.antraege.model.Antrag;
import de.timecraft.antraege.model.Antragsstatus;
import de.timecraft.antraege.model.Antragstyp;
import de.timecraft.antraege.model.Zeitkorrekturantrag;
import de.timecraft.antraege.service.AntragAnsicht;
import de.timecraft.zeiterfassung.api.Standort;
import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * Deutsche Anzeigetexte und Status-Kennzeichen für die Views von M5.
 * <p>
 * Hier steht nur Darstellung (Datumsformate, Kurztitel, Statustexte wie im Mockup), keine Fachregel.
 * Die Texte sind an einer Stelle gesammelt, damit Liste und Prüfansicht gleich aussehen.
 *
 * @author Alper Sayar
 */
final class AntragTexte {

    static final ZoneId ZONE = ZoneId.of("Europe/Berlin");
    static final DateTimeFormatter DATUM = DateTimeFormatter.ofPattern("dd.MM.yyyy");
    static final DateTimeFormatter TAG_MONAT = DateTimeFormatter.ofPattern("dd.MM.");
    static final DateTimeFormatter WOCHENTAG_DATUM = DateTimeFormatter.ofPattern("EE dd.MM.yyyy", Locale.GERMAN);
    static final DateTimeFormatter UHRZEIT = DateTimeFormatter.ofPattern("HH:mm");
    static final DateTimeFormatter DATUM_UHRZEIT = DateTimeFormatter.ofPattern("dd.MM.yyyy, HH:mm");

    private AntragTexte() {
    }

    /** Typ für die Auswahl im Formular; Storno steht dort für "Änderung / Storno". */
    static String auswahlname(Antragstyp typ) {
        return typ == Antragstyp.STORNO ? "Änderung / Storno" : typ.bezeichnung();
    }

    /** Kurztitel aus Antragstyp und Zeitraum (Tag und Monat), wie im Mockup „Antrag erstellen“. */
    static String titel(AntragAnsicht ansicht) {
        String typ = ansicht.typ().bezeichnung();
        if (ansicht.antrag().getBezugsantragId() != null && ansicht.typ() != Antragstyp.STORNO) {
            typ += " (Änderung)";
        }
        String zeitraum = zeitraum(ansicht.antrag(), ansicht.bezugsantrag());
        return zeitraum.isEmpty() ? typ : typ + " · " + zeitraum;
    }

    /**
     * Zeitraum eines Antrags: bei Abwesenheit von–bis, bei Zeitkorrektur der Tag der Buchung, bei Storno
     * der Zeitraum des Bezugsantrags.
     */
    static String zeitraum(Antrag antrag, Antrag bezug) {
        if (antrag instanceof Abwesenheitsantrag abwesenheit) {
            return zeitraum(abwesenheit.getVon(), abwesenheit.getBis());
        }
        if (antrag instanceof Zeitkorrekturantrag korrektur) {
            return tag(korrektur.getAlterBeginn()).format(TAG_MONAT);
        }
        return bezug == null ? "" : zeitraum(bezug, null);
    }

    /** Wichtigste Änderung einer Zeitkorrektur, z. B. "Ende 15:15 → 15:45" (Mockup "Meine Anträge"). */
    static String korrektur(Zeitkorrekturantrag korrektur) {
        if (!korrektur.getNeuesEnde().equals(korrektur.getAltesEnde())) {
            return "Ende " + uhrzeit(korrektur.getAltesEnde()) + " → " + uhrzeit(korrektur.getNeuesEnde());
        }
        if (!korrektur.getNeuerBeginn().equals(korrektur.getAlterBeginn())) {
            return "Beginn " + uhrzeit(korrektur.getAlterBeginn()) + " → " + uhrzeit(korrektur.getNeuerBeginn());
        }
        if (korrektur.getNeuerStandort() != korrektur.getAlterStandort()) {
            return "Standort " + standort(korrektur.getAlterStandort()) + " → " + standort(korrektur.getNeuerStandort());
        }
        return "Projekt geändert";
    }

    /** Kurzer Zeitraum wie im Mockup: ein einzelner Tag, Tage im selben Monat oder über den Monatswechsel. */
    static String zeitraum(LocalDate von, LocalDate bis) {
        if (von.equals(bis)) {
            return von.format(TAG_MONAT);
        }
        if (von.getMonth() == bis.getMonth() && von.getYear() == bis.getYear()) {
            return String.format("%02d.–", von.getDayOfMonth()) + bis.format(TAG_MONAT);
        }
        return von.format(TAG_MONAT) + "–" + bis.format(TAG_MONAT);
    }

    /** Status als farbiges Kennzeichen (Lumo-Badge). Für den Antragsteller heißt OFFEN "beantragt". */
    static Span statusKennzeichen(AntragAnsicht ansicht, boolean sichtDesAntragstellers) {
        return statusKennzeichen(ansicht.antrag().getStatus(), statustext(ansicht, sichtDesAntragstellers));
    }

    /** Kennzeichen mit eigenem Text, z. B. für Materialanträge aus M4 in der Prüfansicht. */
    static Span statusKennzeichen(Antragsstatus status, String text) {
        Span kennzeichen = new Span(text);
        kennzeichen.getElement().getThemeList().add("badge");
        switch (status) {
            case OFFEN -> kennzeichen.getElement().getThemeList().add("warning");
            case GENEHMIGT -> kennzeichen.getElement().getThemeList().add("success");
            case ABGELEHNT -> kennzeichen.getElement().getThemeList().add("error");
            case ZURUECKGEZOGEN -> kennzeichen.getElement().getThemeList().add("contrast");
        }
        return kennzeichen;
    }

    /** Text zum Status. Für den Antragsteller heißt „offen“ noch „beantragt“, eine genehmigte Krankmeldung „bestätigt“. */
    static String statustext(AntragAnsicht ansicht, boolean sichtDesAntragstellers) {
        return switch (ansicht.antrag().getStatus()) {
            case OFFEN -> sichtDesAntragstellers ? "beantragt" : "offen";
            case GENEHMIGT -> ansicht.typ() == Antragstyp.KRANKHEIT ? "bestätigt" : "genehmigt";
            case ABGELEHNT -> "abgelehnt";
            case ZURUECKGEZOGEN -> "zurückgezogen";
        };
    }

    /** Menge mit Einheit ohne unnötige Nachkommastellen, z. B. "2,5 m²". */
    static String menge(BigDecimal menge, String einheit) {
        NumberFormat format = NumberFormat.getNumberInstance(Locale.GERMANY);
        format.setMaximumFractionDigits(2);
        return format.format(menge) + " " + einheit;
    }

    /** Betrag in Euro, z. B. "1.105,00 €". */
    static String euro(BigDecimal betrag) {
        NumberFormat format = NumberFormat.getNumberInstance(Locale.GERMANY);
        format.setMinimumFractionDigits(2);
        format.setMaximumFractionDigits(2);
        return format.format(betrag) + " €";
    }

    /** Standort auf Deutsch, „–“ wenn keiner angegeben ist. */
    static String standort(Standort standort) {
        if (standort == null) {
            return "–";
        }
        return switch (standort) {
            case BUERO -> "Büro";
            case HOMEOFFICE -> "Homeoffice";
            case UNTERWEGS -> "Unterwegs";
        };
    }

    /** Minuten als Stunden:Minuten, „–“ wenn nichts angegeben ist. */
    static String dauer(Integer minuten) {
        if (minuten == null) {
            return "–";
        }
        return minuten / 60 + ":" + String.format("%02d", Math.abs(minuten % 60));
    }

    /** Kalendertag eines Zeitpunkts in Berlin. */
    static LocalDate tag(Instant zeitpunkt) {
        return LocalDate.ofInstant(zeitpunkt, ZONE);
    }

    /** Uhrzeit eines Zeitpunkts in Berlin, z. B. 14:30. */
    static String uhrzeit(Instant zeitpunkt) {
        return zeitpunkt.atZone(ZONE).format(UHRZEIT);
    }

    /** Datum und Uhrzeit eines Zeitpunkts in Berlin. */
    static String datumUhrzeit(Instant zeitpunkt) {
        return zeitpunkt.atZone(ZONE).format(DATUM_UHRZEIT);
    }
}
