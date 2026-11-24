package pl.wycieczki.product.repository;

import org.springframework.stereotype.Repository;
import pl.wycieczki.product.domain.AttractionRelations;

/** Graf relacji w pamięci (prototyp). Dane znikają po restarcie aplikacji. */
@Repository
public class InMemoryRelationRepository implements RelationRepository {

    private AttractionRelations relations = new AttractionRelations();

    @Override
    public synchronized AttractionRelations load() {
        return relations;
    }

    @Override
    public synchronized void save(AttractionRelations relations) {
        this.relations = relations;
    }
}
