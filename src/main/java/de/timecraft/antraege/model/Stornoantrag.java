package de.timecraft.antraege.model;

import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;
import jakarta.persistence.PrimaryKeyJoinColumn;
import jakarta.persistence.Table;

/**
 * Storno eines genehmigten Antrags (Tabelle stornoantrag, nur antrag_id; Teamentscheidung).
 * <p>
 * Ein Storno braucht keine eigenen Spalten: Welcher Antrag storniert wird, steht in
 * {@code bezugsantrag_id}, der Grund in {@code begruendung} der Basistabelle. Stornieren lassen sich
 * nur genehmigte Abwesenheiten (Entscheidung Alper Sayar). Wird das Storno genehmigt, hebt M2 die
 * Abwesenheit auf; der ursprüngliche Antrag bleibt mit Status GENEHMIGT erhalten, damit der Verlauf
 * nachvollziehbar bleibt (FA-M5-17).
 *
 * @author Alper Sayar
 */
@Entity
@Table(name = "stornoantrag")
@DiscriminatorValue("STORNO")
@PrimaryKeyJoinColumn(name = "antrag_id")
public class Stornoantrag extends Antrag {
}
