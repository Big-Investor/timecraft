package de.timecraft.zeiterfassung.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import de.timecraft.zeiterfassung.model.Pause;

/**
 * Zugriff auf die Tabelle "pause".
 * <p>
 * Spring Data baut die Abfragen allein aus den Methodennamen. "Zeiteintrag_Id" heißt: die ID des verbundenen
 * Zeiteintrags.
 *
 * @author Noah Cipa
 */
public interface PauseRepository extends JpaRepository<Pause, Long> {

    /** Die laufende Pause eines Zeiteintrags (Ende ist noch leer). Leer, wenn keine Pause läuft. */
    Optional<Pause> findByZeiteintrag_IdAndEndeIsNull(long zeiteintragId);

    /** Alle Pausen eines Zeiteintrags, auch eine laufende. */
    List<Pause> findByZeiteintrag_Id(long zeiteintragId);
}
