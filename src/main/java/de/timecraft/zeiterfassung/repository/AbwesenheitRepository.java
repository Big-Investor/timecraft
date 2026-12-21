package de.timecraft.zeiterfassung.repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

import de.timecraft.zeiterfassung.model.Abwesenheit;
import jakarta.persistence.LockModeType;

/**
 * Zugriff auf die Tabelle "abwesenheit".
 * <p>
 * Spring Data baut die Abfragen allein aus den Methodennamen. Zwei Zeiträume berühren sich, wenn die Abwesenheit
 * spätestens am letzten Tag beginnt (von kleiner-gleich bis) und frühestens am ersten Tag endet (bis größer-gleich
 * von). Deshalb kommt in den Parametern zuerst {@code bis} und dann {@code von}.
 *
 * @author Noah Cipa
 */
public interface AbwesenheitRepository extends JpaRepository<Abwesenheit, Long> {

    /** Abwesenheiten einer Person, die den Zeitraum berühren. */
    List<Abwesenheit> findByMitarbeiterIdAndVonLessThanEqualAndBisGreaterThanEqual(long mitarbeiterId, LocalDate bis, LocalDate von);

    /** Abwesenheiten aller Personen, die den Zeitraum berühren, sortiert nach dem ersten Tag (für den Kalender). */
    List<Abwesenheit> findByVonLessThanEqualAndBisGreaterThanEqualOrderByVon(LocalDate bis, LocalDate von);

    /** Die Abwesenheit, die aus diesem Antrag von M5 entstanden ist. */
    Optional<Abwesenheit> findByAntragId(long antragId);

    /** Alle Abwesenheiten der Person, bis zum Ende der Transaktion für andere gesperrt (SELECT ... FOR UPDATE). */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    List<Abwesenheit> findWithLockByMitarbeiterId(long mitarbeiterId);
}
