package de.timecraft.zeiterfassung.repository;

import java.util.List;

import org.springframework.data.repository.Repository;

import de.timecraft.zeiterfassung.model.Aenderungsprotokoll;

/**
 * Zugriff auf das Änderungsprotokoll. Bewusst nur Speichern und Lesen: Protokolleinträge lassen sich nicht ändern
 * oder löschen (QA-M6-05).
 *
 * @author Bennet Antonio Brinkmeier
 */
public interface AenderungsprotokollRepository extends Repository<Aenderungsprotokoll, Long> {

    /** Speichert einen neuen Protokolleintrag. */
    Aenderungsprotokoll save(Aenderungsprotokoll eintrag);

    /** Die Änderungshistorie eines Zeiteintrags, älteste Änderung zuerst. */
    List<Aenderungsprotokoll> findByZeiteintrag_IdOrderByZeitpunkt(long zeiteintragId);
}
