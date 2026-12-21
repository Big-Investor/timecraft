package de.timecraft.zeiterfassung.model;

import java.time.Instant;

import de.timecraft.geruest.common.FachlicheException;
import de.timecraft.zeiterfassung.api.Standort;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Ein Zeiteintrag: Beginn, Ende, Standort und optional ein Projekt. Jede Instanz dieser Klasse ist eine Zeile der
 * Tabelle "zeiteintrag".
 * <p>
 * Beginn und Ende sind Zeitpunkte (Instant). In Datum und Uhrzeit für Europe/Berlin werden sie erst im Service und
 * in der Oberfläche umgerechnet.
 * <p>
 * Die Klasse prüft nur, ob das Ende zum Beginn passt. Alle anderen Regeln prüft der ZeiteintragService.
 *
 * @author Noah Cipa
 */
@Entity
@Table(name = "zeiteintrag")
public class Zeiteintrag {

    /** Spalte zeiteintrag_id (BIGINT, Primärschlüssel). Die Datenbank zählt automatisch hoch. */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "zeiteintrag_id")
    private Long id;

    /**
     * Spalte mitarbeiter_id (BIGINT, Pflicht): die Person, der die Zeit gehört. Nur die Zahl, keine Verbindung zur
     * Mitarbeiter-Tabelle (die gehört zu Modul M1).
     */
    @Column(name = "mitarbeiter_id", nullable = false)
    private long mitarbeiterId;

    /**
     * Spalte projekt_id (BIGINT, darf leer sein): das Projekt, auf das gestempelt wurde. Nur die Zahl, weil die
     * Projekt-Tabelle zu Modul M3 gehört.
     */
    @Column(name = "projekt_id")
    private Long projektId;

    /** Spalte beginn (Zeitpunkt, Pflicht). */
    @Column(nullable = false)
    private Instant beginn;

    /** Spalte ende (Zeitpunkt, darf leer sein): null heißt, der Zeiteintrag läuft noch. */
    private Instant ende;

    /** Spalte standort (VARCHAR(12), Pflicht): als Text gespeichert, z. B. "HOMEOFFICE". */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 12)
    private Standort standort;

    /**
     * Spalte notiz (VARCHAR(255), darf leer sein): Kann-Anforderung FA-M2-K1, zurückgestellt. Es gibt nur die
     * Spalte, keine Oberfläche.
     */
    @Column(length = 255)
    private String notiz;

    /**
     * Spalte geaendert (BOOLEAN, darf leer sein): true, wenn der Eintrag über BuchungsAenderung geändert oder
     * angelegt wurde.
     */
    private Boolean geaendert;

    protected Zeiteintrag() {
        // Nur für JPA: Hibernate braucht einen Konstruktor ohne Parameter, um Zeilen zu laden.
    }

    /** Beginnt einen neuen Zeiteintrag. Er läuft, bis {@link #ausstempeln} das Ende setzt. */
    public Zeiteintrag(long mitarbeiterId, Instant beginn, Standort standort, Long projektId) {
        this.mitarbeiterId = mitarbeiterId;
        this.beginn = beginn;
        this.standort = standort;
        this.projektId = projektId;
    }

    public Long getId() {
        return id;
    }

    public long getMitarbeiterId() {
        return mitarbeiterId;
    }

    public Long getProjektId() {
        return projektId;
    }

    public Instant getBeginn() {
        return beginn;
    }

    public Instant getEnde() {
        return ende;
    }

    public Standort getStandort() {
        return standort;
    }

    /** Wurde der Eintrag nachträglich geändert? Eine leere Spalte (null) zählt als nein. */
    public boolean isGeaendert() {
        return Boolean.TRUE.equals(geaendert);
    }

    /**
     * Ersetzt die Werte bei einer Korrektur und merkt sich, dass der Eintrag geändert wurde. Ob die neuen Werte
     * erlaubt sind, prüft vorher der BuchungsAenderungService.
     */
    public void aendern(Instant beginn, Instant ende, Standort standort, Long projektId) {
        this.beginn = beginn;
        this.ende = ende;
        this.standort = standort;
        this.projektId = projektId;
        this.geaendert = true;
    }

    /** Für Einträge, die der BuchungsAenderungService neu anlegt: Auch sie gelten als geändert. */
    public void alsGeaendertMarkieren() {
        this.geaendert = true;
    }

    /**
     * Setzt das Ende. Ist der Eintrag schon beendet oder läge das Ende vor dem Beginn, gibt es eine Meldung und
     * nichts ändert sich.
     */
    public void ausstempeln(Instant ende) {
        if (this.ende != null) {
            throw new FachlicheException("Der Zeiteintrag ist schon beendet.");
        }
        if (ende.isBefore(beginn)) {
            throw new FachlicheException("Das Ende darf nicht vor dem Beginn liegen.");
        }
        this.ende = ende;
    }
}
