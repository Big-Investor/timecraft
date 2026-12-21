package de.timecraft.zeiterfassung.repository;

import java.time.LocalDate;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import de.timecraft.zeiterfassung.model.Feiertag;

/**
 * Zugriff auf die Tabelle "feiertag".
 *
 * @author Bennet Antonio Brinkmeier
 */
public interface FeiertagRepository extends JpaRepository<Feiertag, Long> {

    /** Prüft, ob an diesem Datum schon ein Feiertag eingetragen ist. */
    boolean existsByDatum(LocalDate datum);

    /** Alle Feiertage, nach Datum sortiert. */
    List<Feiertag> findAllByOrderByDatum();

    /** Die Feiertage in einem Zeitraum (beide Tage zählen mit), nach Datum sortiert. */
    List<Feiertag> findByDatumBetweenOrderByDatum(LocalDate von, LocalDate bis);
}
