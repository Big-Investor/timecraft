package de.timecraft.material.repository;

import de.timecraft.material.model.Materialposition;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * @author Tharsan Arumuganathar
 */
public interface MaterialpositionRepository extends JpaRepository<Materialposition, Long> {

    /**
     * @param projektId Projekt
     * @return Positionen des Projekts in Anlagereihenfolge
     */
    List<Materialposition> findByProjektIdOrderByIdAsc(long projektId);

    /**
     * @param projektId Projekt
     * @param materialId Material
     * @return true, wenn das Material im Projekt schon eingeplant ist
     */
    boolean existsByProjektIdAndMaterialId(long projektId, long materialId);

    /**
     * @param projektId Projekt
     * @param materialId Material
     * @return die Position des Materials im Projekt, falls eingeplant
     */
    Optional<Materialposition> findByProjektIdAndMaterialId(long projektId, long materialId);
}
