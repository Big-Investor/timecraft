package de.timecraft.material.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Verbrauchtes Material, das ein Mitarbeiter beim Ausstempeln zurueckmeldet (FA-M4-K2, Tabelle
 * materialrueckmeldung). Zeiteintrag (M2) und Mitarbeiter (M1) nur als ID. Unveraenderlich.
 *
 * @author Tharsan Arumuganathar
 */
@Entity
@Table(name = "materialrueckmeldung")
public class Materialrueckmeldung {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "materialrueckmeldung_id")
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "materialposition_id", nullable = false, updatable = false)
    private Materialposition materialposition;

    @Column(name = "zeiteintrag_id", nullable = false, updatable = false)
    private long zeiteintragId;

    @Column(name = "mitarbeiter_id", nullable = false, updatable = false)
    private long mitarbeiterId;

    @Column(name = "menge", nullable = false, updatable = false, precision = 10, scale = 2)
    private BigDecimal menge;

    @Column(name = "zeitpunkt", nullable = false, updatable = false)
    private LocalDateTime zeitpunkt;

    protected Materialrueckmeldung() {
        // Nur fuer JPA
    }

    /**
     * @param materialposition verbrauchtes Material des Projekts
     * @param zeiteintragId beendete Buchung aus M2
     * @param mitarbeiterId meldende Person
     * @param menge verbrauchte Menge
     * @param zeitpunkt Zeitpunkt der Meldung (Europe/Berlin)
     */
    public Materialrueckmeldung(Materialposition materialposition, long zeiteintragId, long mitarbeiterId,
            BigDecimal menge, LocalDateTime zeitpunkt) {
        this.materialposition = materialposition;
        this.zeiteintragId = zeiteintragId;
        this.mitarbeiterId = mitarbeiterId;
        this.menge = menge;
        this.zeitpunkt = zeitpunkt;
    }

    public Long getId() {
        return id;
    }

    public Materialposition getMaterialposition() {
        return materialposition;
    }

    public long getZeiteintragId() {
        return zeiteintragId;
    }

    public long getMitarbeiterId() {
        return mitarbeiterId;
    }

    public BigDecimal getMenge() {
        return menge;
    }

    public LocalDateTime getZeitpunkt() {
        return zeitpunkt;
    }
}
