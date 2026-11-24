package pl.wycieczki.product.api;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import pl.wycieczki.product.api.RelationDtos.RelationRequest;
import pl.wycieczki.product.api.RelationDtos.RelationResponse;
import pl.wycieczki.product.domain.AttractionId;
import pl.wycieczki.product.domain.AttractionRelation;
import pl.wycieczki.product.domain.RelationType;
import pl.wycieczki.product.service.CatalogService;

import java.util.List;
import java.util.UUID;

/** REST API relacji między atrakcjami (wymaga / wyklucza / uzupełnia). */
@RestController
@RequestMapping("/api/relations")
public class RelationController {

    private final CatalogService catalog;

    public RelationController(CatalogService catalog) {
        this.catalog = catalog;
    }

    @GetMapping
    public List<RelationResponse> list() {
        return catalog.relations().stream().map(r -> RelationResponse.from(r, catalog::nameOf)).toList();
    }

    @PostMapping
    public ResponseEntity<RelationResponse> add(@RequestBody RelationRequest request) {
        AttractionRelation added = catalog.addRelation(request.fromId(), request.toId(), request.requiredType());
        return ResponseEntity.status(HttpStatus.CREATED).body(RelationResponse.from(added, catalog::nameOf));
    }

    /** DELETE /api/relations?from=...&to=...&type=REQUIRES */
    @DeleteMapping
    public ResponseEntity<Void> remove(@RequestParam("from") UUID from, @RequestParam("to") UUID to,
                                       @RequestParam("type") RelationType type) {
        catalog.removeRelation(new AttractionId(from), new AttractionId(to), type);
        return ResponseEntity.noContent().build();
    }
}
