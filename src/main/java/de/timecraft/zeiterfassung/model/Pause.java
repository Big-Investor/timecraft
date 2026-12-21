package de.timecraft.zeiterfassung.model;

import java.time.Instant;

import de.timecraft.geruest.common.FachlicheException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/**
 * Eine Pause innerhalb eines Zeiteintrags (FA-M2-04). Jede Instanz dieser Klasse ist eine Zeile der Tabelle "pause".
 * <p>
 * Ein Zeiteintrag kann beliebig viele Pausen haben, aber höchstens eine laufende. Das prüft der ZeiteintragService.
 *
 * @author Noah Cipa
 */
@Entity
@Table(name = "pause")
public class Pause {

    /** Spalte pause_id (BIGINT, Primärschlüssel). Die Datenbank zählt automatisch hoch. */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "pause_id")
    private Long id;

    /**
     * Spalte zeiteintrag_id (BIGINT, Pflicht): der Zeiteintrag, zu dem die Pause gehört. Beide Tabellen gehören zu
     * M2, deshalb ist das eine echte Verbindung mit Fremdschlüssel. LAZY heißt: Der Zeiteintrag wird erst geladen,
     * wenn er gebraucht wird.
     */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "zeiteintrag_id", nullable = false)
    private Zeiteintrag zeiteintrag;

    /** Spalte beginn (Zeitpunkt, Pflicht). */
    @Column(nullable = false)
    private Instant beginn;

    /** Spalte ende (Zeitpunkt, darf leer sein): null heißt, die Pause läuft noch. */
    private Instant ende;

    protected Pause() {
        // Nur für JPA: Hibernate braucht einen Konstruktor ohne Parameter, um Zeilen zu laden.
    }

    /** Startet eine Pause. Das Ende bleibt leer, bis {@link #pauseBeenden} es setzt. */
    public Pause(Zeiteintrag zeiteintrag, Instant beginn) {
        this.zeiteintrag = zeiteintrag;
        this.beginn = beginn;
    }

    public Long getId() {
        return id;
    }

    public long getZeiteintragId() {
        return zeiteintrag.getId();
    }

    public Instant getBeginn() {
        return beginn;
    }

    public Instant getEnde() {
        return ende;
    }

    /**
     * Setzt das Ende der Pause. Ist sie schon beendet oder läge das Ende vor dem Beginn, gibt es eine Meldung und
     * nichts ändert sich.
     */
    public void pauseBeenden(Instant ende) {
        if (this.ende != null) {
            throw new FachlicheException("Die Pause ist schon beendet.");
        }
        if (ende.isBefore(beginn)) {
            throw new FachlicheException("Das Ende der Pause darf nicht vor ihrem Beginn liegen.");
        }
        this.ende = ende;
    }
}
