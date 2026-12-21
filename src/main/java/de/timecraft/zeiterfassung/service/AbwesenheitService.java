package de.timecraft.zeiterfassung.service;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import de.timecraft.benutzer.api.MitarbeiterAuskunft;
import de.timecraft.benutzer.api.MitarbeiterInfo;
import de.timecraft.benutzer.api.Rolle;
import de.timecraft.benutzer.api.UrlaubsDaten;
import de.timecraft.geruest.common.FachlicheException;
import de.timecraft.geruest.common.NichtGefundenException;
import de.timecraft.geruest.common.ZugriffVerweigertException;
import de.timecraft.zeiterfassung.api.AbwesenheitsArt;
import de.timecraft.zeiterfassung.api.AbwesenheitsUebernahme;
import de.timecraft.zeiterfassung.model.Abwesenheit;
import de.timecraft.zeiterfassung.model.AbwesenheitImKalender;
import de.timecraft.zeiterfassung.model.AbwesenheitsTag;
import de.timecraft.zeiterfassung.model.Urlaubskonto;
import de.timecraft.zeiterfassung.repository.AbwesenheitRepository;

/**
 * Die Fachlogik für genehmigte Abwesenheiten: übernehmen, aufheben, Kalender, Urlaubstage und Resturlaub (FA-M2-18
 * bis FA-M2-21, FA-M2-K5).
 * <p>
 * Beantragt und entschieden wird in M5. M5 nutzt dafür die Schnittstelle {@link AbwesenheitsUebernahme}. Deren
 * Methoden prüfen hier keine Rechte, das macht M5 vor dem Aufruf.
 * <p>
 * Datensparsamkeit: Die Art einer Abwesenheit sehen nur der Betroffene und sein Vorgesetzter.
 *
 * @author Noah Cipa
 */
@Service
public class AbwesenheitService implements AbwesenheitsUebernahme {

    private final AbwesenheitRepository abwesenheitRepository;
    private final FeiertagService feiertagService;
    private final MitarbeiterAuskunft mitarbeiterAuskunft;
    private final ZugriffsPruefung zugriffsPruefung;

    public AbwesenheitService(AbwesenheitRepository abwesenheitRepository, FeiertagService feiertagService,
            MitarbeiterAuskunft mitarbeiterAuskunft, ZugriffsPruefung zugriffsPruefung) {
        this.abwesenheitRepository = abwesenheitRepository;
        this.feiertagService = feiertagService;
        this.mitarbeiterAuskunft = mitarbeiterAuskunft;
        this.zugriffsPruefung = zugriffsPruefung;
    }

    /** Arbeitstag laut Arbeitszeitmodell aus M1 und kein Feiertag. Ohne Rechteprüfung. */
    boolean istArbeitstag(MitarbeiterInfo mitarbeiter, LocalDate tag) {
        return mitarbeiter.arbeitstage().contains(tag.getDayOfWeek()) && !feiertagService.istFeiertag(tag);
    }

    /**
     * Tage mit Soll im Zeitkonto: Arbeitstage ohne Feiertag und ohne genehmigte Abwesenheit. Feiertage und
     * Abwesenheiten werden einmal für den ganzen Zeitraum geladen (QA-A-03). Ohne Rechteprüfung.
     */
    int anzahlSollTage(MitarbeiterInfo mitarbeiter, LocalDate von, LocalDate bis) {
        if (von.isAfter(bis)) {
            return 0;
        }
        Set<LocalDate> feiertage = feiertagService.datenImZeitraum(von, bis);
        List<Abwesenheit> abwesenheiten = beruehrende(mitarbeiter.mitarbeiterId(), von, bis);
        int tage = 0;
        for (LocalDate tag = von; !tag.isAfter(bis); tag = tag.plusDays(1)) {
            if (mitarbeiter.arbeitstage().contains(tag.getDayOfWeek()) && !feiertage.contains(tag)
                    && !liegtIn(abwesenheiten, tag)) {
                tage++;
            }
        }
        return tage;
    }

    /** Liegt der Tag in einer dieser Abwesenheiten? Der erste und der letzte Tag zählen mit. */
    private boolean liegtIn(List<Abwesenheit> abwesenheiten, LocalDate tag) {
        return abwesenheiten.stream()
                .anyMatch(abwesenheit -> !tag.isBefore(abwesenheit.getVon()) && !tag.isAfter(abwesenheit.getBis()));
    }

    /**
     * Zahl der Urlaubstage im Zeitraum, für den Urlaubsantrag in M5 (FA-M2-19). Feiertage und arbeitsfreie Tage laut
     * Arbeitszeitmodell zählen nicht mit.
     */
    @Override
    @Transactional(readOnly = true)
    public int urlaubstage(long mitarbeiterId, LocalDate von, LocalDate bis) {
        pruefeZeitraum(von, bis);
        MitarbeiterInfo mitarbeiter = mitarbeiter(mitarbeiterId);
        return (int) von.datesUntil(bis.plusDays(1)).filter(tag -> istArbeitstag(mitarbeiter, tag)).count();
    }

    /**
     * Eigenes Urlaubskonto: Resturlaub ist Anspruch plus Übertrag aus M1 minus alle genehmigten Urlaubstage
     * des Jahres, auch künftige (FA-M2-K5). Fremde Konten gibt es nicht, daraus ginge die Art "Urlaub"
     * hervor (FA-M2-20).
     */
    @Transactional(readOnly = true)
    public Urlaubskonto urlaubskonto(long angemeldeteId, Rolle rolle, int jahr) {
        zugriffsPruefung.pruefeZeiterfassung(rolle);
        int genommen = genehmigteUrlaubstage(angemeldeteId, jahr);
        Optional<UrlaubsDaten> gefunden = mitarbeiterAuskunft.urlaubsdaten(angemeldeteId, jahr);
        if (gefunden.isEmpty()) {
            return new Urlaubskonto(jahr, null, null, genommen, null);
        }
        UrlaubsDaten daten = gefunden.get();
        int rest = daten.anspruchTage() + daten.uebertragTage() - genommen;
        return new Urlaubskonto(jahr, daten.anspruchTage(), daten.uebertragTage(), genommen, rest);
    }

    /**
     * Genehmigte Urlaubstage in diesem Jahr, ohne Krankheit und Sonstiges. Geht ein Urlaub über den Jahreswechsel,
     * zählt nur der Teil in diesem Jahr.
     */
    private int genehmigteUrlaubstage(long mitarbeiterId, int jahr) {
        LocalDate jahresAnfang = LocalDate.of(jahr, 1, 1);
        LocalDate jahresEnde = LocalDate.of(jahr, 12, 31);
        int tage = 0;
        for (Abwesenheit abwesenheit : beruehrende(mitarbeiterId, jahresAnfang, jahresEnde)) {
            if (abwesenheit.getArt() != AbwesenheitsArt.URLAUB) {
                continue;
            }
            LocalDate von = abwesenheit.getVon().isBefore(jahresAnfang) ? jahresAnfang : abwesenheit.getVon();
            LocalDate bis = abwesenheit.getBis().isAfter(jahresEnde) ? jahresEnde : abwesenheit.getBis();
            tage = tage + urlaubstage(mitarbeiterId, von, bis);
        }
        return tage;
    }

    /** Gibt es in diesem Zeitraum schon eine genehmigte Abwesenheit? M5 fragt das bei der Prüfung eines Antrags. */
    @Override
    @Transactional(readOnly = true)
    public boolean ueberschneidetAbwesenheit(long mitarbeiterId, LocalDate von, LocalDate bis) {
        pruefeZeitraum(von, bis);
        return !beruehrende(mitarbeiterId, von, bis).isEmpty();
    }

    /**
     * Hat die Person an diesem Tag eine genehmigte Abwesenheit? Ohne Rechteprüfung, nur für andere Services dieses
     * Moduls.
     */
    boolean istAbwesend(long mitarbeiterId, LocalDate tag) {
        return !beruehrende(mitarbeiterId, tag, tag).isEmpty();
    }

    /**
     * Legt die Abwesenheit zu einem genehmigten Antrag aus M5 an und gibt ihre ID zurück (FA-M2-18). Gibt es im
     * Zeitraum schon eine, kommt eine Meldung und nichts wird gespeichert.
     */
    @Override
    @Transactional
    public long uebernehmen(long antragId, long mitarbeiterId, AbwesenheitsArt art, LocalDate von, LocalDate bis) {
        if (art == null) {
            throw new FachlicheException("Bitte geben Sie die Art der Abwesenheit an.");
        }
        pruefeZeitraum(von, bis);
        // Nur als Prüfung: Kennt M1 die Person nicht, bricht der Aufruf hier mit einer Meldung ab.
        mitarbeiter(mitarbeiterId);
        // Ein zweiter Aufruf für dieselbe Person wartet hier; vor der ersten Abwesenheit gibt es nichts zu sperren
        abwesenheitRepository.findWithLockByMitarbeiterId(mitarbeiterId);
        if (ueberschneidetAbwesenheit(mitarbeiterId, von, bis)) {
            throw new FachlicheException("In diesem Zeitraum gibt es schon eine Abwesenheit.");
        }
        Abwesenheit gespeichert = abwesenheitRepository.save(new Abwesenheit(mitarbeiterId, antragId, art, von, bis));
        return gespeichert.getId();
    }

    /** Löscht eine Abwesenheit wieder. M5 ruft das bei einem Storno oder einer genehmigten Änderung auf. */
    @Override
    @Transactional
    public void aufheben(long abwesenheitId) {
        Abwesenheit abwesenheit = abwesenheitRepository.findById(abwesenheitId)
                .orElseThrow(() -> new NichtGefundenException("Die Abwesenheit wurde nicht gefunden."));
        abwesenheitRepository.delete(abwesenheit);
    }

    /** Die ID der Abwesenheit, die aus diesem Antrag entstanden ist. Leer, wenn es keine gibt. */
    @Override
    @Transactional(readOnly = true)
    public Optional<Long> abwesenheitZuAntrag(long antragId) {
        return abwesenheitRepository.findByAntragId(antragId).map(Abwesenheit::getId);
    }

    /**
     * Alle genehmigten Abwesenheiten eines Monats für den Kalender (FA-M2-20). Die Art sehen nur der Betroffene und
     * sein Vorgesetzter, alle anderen sehen "abwesend".
     * <p>
     * Abwesenheiten von Mitarbeitern, die M1 nicht kennt, fehlen im Kalender, statt ihn scheitern zu lassen. Admins
     * sehen den Kalender nicht (Datensparsamkeit, Entscheidung Noah 09.12.2026).
     */
    @Transactional(readOnly = true)
    public List<AbwesenheitImKalender> kalender(long angemeldeteId, Rolle rolle, YearMonth monat) {
        ZugriffsPruefung.pruefeAngemeldet(rolle);
        if (rolle == Rolle.ADMIN) {
            throw new ZugriffVerweigertException("Admins sehen den Abwesenheitskalender nicht.");
        }
        List<AbwesenheitImKalender> ergebnis = new ArrayList<>();
        for (Abwesenheit abwesenheit : abwesenheitRepository.findByVonLessThanEqualAndBisGreaterThanEqualOrderByVon(
                monat.atEndOfMonth(), monat.atDay(1))) {
            Optional<MitarbeiterInfo> gefunden = mitarbeiterAuskunft.finde(abwesenheit.getMitarbeiterId());
            if (gefunden.isEmpty()) {
                continue;
            }
            MitarbeiterInfo abwesender = gefunden.get();
            int arbeitstage = arbeitstage(abwesender, abwesenheit, monat.atDay(1), monat.atEndOfMonth()).size();
            ergebnis.add(new AbwesenheitImKalender(abwesender.mitarbeiterId(), abwesender.name(),
                    abwesenheit.getVon(), abwesenheit.getBis(), sichtbareArt(angemeldeteId, abwesender, abwesenheit),
                    arbeitstage));
        }
        return ergebnis;
    }

    /**
     * Arbeitstage mit genehmigter Abwesenheit im Zeitraum für die Zeitenübersicht. Das Leserecht prüft der
     * Aufrufer. Die Art ist nur für den Betroffenen und seinen Vorgesetzten gesetzt.
     */
    List<AbwesenheitsTag> abwesenheitsTage(long betrachterId, long mitarbeiterId, LocalDate von, LocalDate bis) {
        List<AbwesenheitsTag> ergebnis = new ArrayList<>();
        for (Abwesenheit abwesenheit : beruehrende(mitarbeiterId, von, bis)) {
            MitarbeiterInfo abwesender = mitarbeiter(mitarbeiterId);
            AbwesenheitsArt art = sichtbareArt(betrachterId, abwesender, abwesenheit);
            for (LocalDate tag : arbeitstage(abwesender, abwesenheit, von, bis)) {
                ergebnis.add(new AbwesenheitsTag(tag, art));
            }
        }
        return ergebnis;
    }

    /** Arbeitstage der Abwesenheit von {@code von} bis einschließlich {@code bis}. */
    private List<LocalDate> arbeitstage(MitarbeiterInfo mitarbeiter, Abwesenheit abwesenheit, LocalDate von,
            LocalDate bis) {
        LocalDate erster = abwesenheit.getVon().isBefore(von) ? von : abwesenheit.getVon();
        LocalDate letzter = abwesenheit.getBis().isAfter(bis) ? bis : abwesenheit.getBis();
        return erster.datesUntil(letzter.plusDays(1)).filter(tag -> istArbeitstag(mitarbeiter, tag)).toList();
    }

    /** Null, wenn der Betrachter die Art nicht sehen darf. */
    private AbwesenheitsArt sichtbareArt(long betrachterId, MitarbeiterInfo abwesender, Abwesenheit abwesenheit) {
        boolean darfArtSehen = abwesender.mitarbeiterId() == betrachterId
                || Long.valueOf(betrachterId).equals(abwesender.vorgesetzterId());
        return darfArtSehen ? abwesenheit.getArt() : null;
    }

    /** Abwesenheiten der Person, die den Zeitraum von bis einschließlich berühren. */
    private List<Abwesenheit> beruehrende(long mitarbeiterId, LocalDate von, LocalDate bis) {
        return abwesenheitRepository.findByMitarbeiterIdAndVonLessThanEqualAndBisGreaterThanEqual(mitarbeiterId, bis,
                von);
    }

    /** Holt die Person aus M1. Kennt M1 sie nicht, gibt es eine Meldung. */
    private MitarbeiterInfo mitarbeiter(long mitarbeiterId) {
        return mitarbeiterAuskunft.finde(mitarbeiterId)
                .orElseThrow(() -> new NichtGefundenException("Der Mitarbeiter wurde nicht gefunden."));
    }

    /** Beide Daten sind Pflicht, und das Bis-Datum darf nicht vor dem Von-Datum liegen. */
    private void pruefeZeitraum(LocalDate von, LocalDate bis) {
        if (von == null || bis == null) {
            throw new FachlicheException("Bitte geben Sie einen Zeitraum ein.");
        }
        if (bis.isBefore(von)) {
            throw new FachlicheException("Das Bis-Datum darf nicht vor dem Von-Datum liegen.");
        }
    }
}
