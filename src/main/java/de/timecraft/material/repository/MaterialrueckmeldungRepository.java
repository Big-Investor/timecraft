package de.timecraft.material.repository;

import de.timecraft.material.model.Materialrueckmeldung;
import java.util.List;
import org.springframework.data.repository.Repository;

/**
 * Nur Anlegen und Lesen: Rueckmeldungen werden nicht geaendert oder geloescht.
 *
 * @author Tharsan Arumuganathar
 */
public interface MaterialrueckmeldungRepository extends Repository<Materialrueckmeldung, Long> {

    /**
     * @param rueckmeldung neue Rueckmeldung
     * @return gespeicherte Rueckmeldung
     */
    Materialrueckmeldung save(Materialrueckmeldung rueckmeldung);

    /**
     * @param zeiteintragId Buchung aus M2
     * @return true, wenn zu dieser Buchung schon Material zurueckgemeldet wurde
     */
    boolean existsByZeiteintragId(long zeiteintragId);

    /**
     * @param projektId Projekt
     * @return alle Rueckmeldungen des Projekts
     */
    List<Materialrueckmeldung> findByMaterialpositionProjektId(long projektId);
}
