package de.timecraft.zeiterfassung.model;

import java.time.LocalDate;

import de.timecraft.zeiterfassung.api.AbwesenheitsArt;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Eine genehmigte Abwesenheit einer Person (Urlaub, Krankheit oder Sonstiges). Jede Instanz dieser Klasse ist eine
 * Zeile der Tabelle "abwesenheit".
 * <p>
 * Angelegt wird sie erst, wenn der Antrag in M5 genehmigt ist (FA-M2-18). Deshalb gibt es hier keinen Status wie
 * "offen" oder "abgelehnt".
 * <p>
 * Diese Klasse enthält nur Daten, keine Fachregeln. Die Regeln prüft der AbwesenheitService.
 *
 * @author Noah Cipa
 */
@Entity
@Table(name = "abwesenheit")
public class Abwesenheit {

    /** Spalte abwesenheit_id (BIGINT, Primärschlüssel). Die Datenbank zählt automatisch hoch. */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "abwesenheit_id")
    private Long id;

    /**
     * Spalte mitarbeiter_id (BIGINT, Pflicht): die abwesende Person. Nur die Zahl, keine Verbindung zur
     * Mitarbeiter-Tabelle (die gehört zu Modul M1).
     */
    @Column(name = "mitarbeiter_id", nullable = false)
    private long mitarbeiterId;

    /**
     * Spalte antrag_id (BIGINT, darf leer sein): der genehmigte Antrag aus M5. Darüber findet M5 die Abwesenheit bei
     * einem Storno wieder.
     */
    @Column(name = "antrag_id")
    private Long antragId;

    /** Spalte art (VARCHAR(10), Pflicht): als Text gespeichert, z. B. "URLAUB". */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private AbwesenheitsArt art;

    /** Spalte von (DATE, Pflicht): der erste Tag der Abwesenheit. */
    @Column(nullable = false)
    private LocalDate von;

    /** Spalte bis (DATE, Pflicht): der letzte Tag der Abwesenheit, er zählt mit. */
    @Column(nullable = false)
    private LocalDate bis;

    protected Abwesenheit() {
        // Nur für JPA: Hibernate braucht einen Konstruktor ohne Parameter, um Zeilen zu laden.
    }

    /**
     * Legt eine neue Abwesenheit an. Setter gibt es nicht: Bei einem Storno oder einer Änderung löscht M5 die
     * Abwesenheit und legt bei Bedarf eine neue an.
     */
    public Abwesenheit(long mitarbeiterId, Long antragId, AbwesenheitsArt art, LocalDate von, LocalDate bis) {
        this.mitarbeiterId = mitarbeiterId;
        this.antragId = antragId;
        this.art = art;
        this.von = von;
        this.bis = bis;
    }

    public Long getId() {
        return id;
    }

    public long getMitarbeiterId() {
        return mitarbeiterId;
    }

    public Long getAntragId() {
        return antragId;
    }

    public AbwesenheitsArt getArt() {
        return art;
    }

    public LocalDate getVon() {
        return von;
    }

    public LocalDate getBis() {
        return bis;
    }
}
