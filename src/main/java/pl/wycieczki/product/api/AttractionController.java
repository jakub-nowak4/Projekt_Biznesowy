package pl.wycieczki.product.api;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import pl.wycieczki.product.api.AttractionDtos.AttractionResponse;
import pl.wycieczki.product.api.AttractionDtos.ChangePriceRequest;
import pl.wycieczki.product.api.AttractionDtos.CreateAttractionRequest;
import pl.wycieczki.product.api.AttractionDtos.PurchaseRequest;
import pl.wycieczki.product.api.AttractionDtos.RestoreRequest;
import pl.wycieczki.product.api.AttractionDtos.SnapshotResponse;
import pl.wycieczki.product.api.AttractionDtos.VersionResponse;
import pl.wycieczki.product.domain.Attraction;
import pl.wycieczki.product.domain.AttractionId;
import pl.wycieczki.product.domain.FeatureType;
import pl.wycieczki.product.domain.SalesPeriod;
import pl.wycieczki.product.domain.Snapshot;
import pl.wycieczki.product.domain.Version;
import pl.wycieczki.product.service.CatalogService;

import java.net.URI;
import java.time.Duration;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * REST API katalogu atrakcji. Tylko tłumaczy HTTP/JSON na wywołania serwisu,
 * nie zawiera żadnych reguł biznesowych.
 */
@RestController
@RequestMapping("/api/attractions")
public class AttractionController {

    private final CatalogService catalog;

    public AttractionController(CatalogService catalog) {
        this.catalog = catalog;
    }

    /** Wszystkie atrakcje albo, z ?sellableOn=2026-12-01, tylko te do kupienia danego dnia. */
    @GetMapping
    public List<AttractionResponse> list(
            @RequestParam(name = "sellableOn", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate sellableOn) {
        List<Attraction> attractions = sellableOn == null ? catalog.findAll() : catalog.findSellableOn(sellableOn);
        return attractions.stream().map(AttractionResponse::from).toList();
    }

    @GetMapping("/{id}")
    public AttractionResponse get(@PathVariable("id") UUID id) {
        return AttractionResponse.from(catalog.get(new AttractionId(id)));
    }

    /** Historia wersji: stare wersje nigdy nie znikają. */
    @GetMapping("/{id}/versions")
    public List<VersionResponse> versions(@PathVariable("id") UUID id) {
        return catalog.get(new AttractionId(id)).versions().stream().map(VersionResponse::from).toList();
    }

    @PostMapping
    public ResponseEntity<AttractionResponse> create(@RequestBody CreateAttractionRequest request) {
        if (request.durationMinutes() == null) {
            throw new IllegalArgumentException("Pole durationMinutes jest wymagane");
        }
        Version first = Version.first(request.name(), Duration.ofMinutes(request.durationMinutes()),
                request.price(), toFeatureTypes(request.features()));
        Attraction created = catalog.create(first, new SalesPeriod(request.salesFrom(), request.salesTo()));
        return ResponseEntity.created(URI.create("/api/attractions/" + created.id()))
                .body(AttractionResponse.from(created));
    }

    @PostMapping("/{id}/publish")
    public AttractionResponse publish(@PathVariable("id") UUID id) {
        return AttractionResponse.from(catalog.publish(new AttractionId(id)));
    }

    @PostMapping("/{id}/withdraw")
    public AttractionResponse withdraw(@PathVariable("id") UUID id) {
        return AttractionResponse.from(catalog.withdraw(new AttractionId(id)));
    }

    @PostMapping("/{id}/restore")
    public AttractionResponse restore(@PathVariable("id") UUID id, @RequestBody RestoreRequest request) {
        SalesPeriod period = new SalesPeriod(request.salesFrom(), request.salesTo());
        return AttractionResponse.from(catalog.restore(new AttractionId(id), period));
    }

    /** Zmiana ceny = nowa wersja oferty. */
    @PutMapping("/{id}/price")
    public AttractionResponse changePrice(@PathVariable("id") UUID id, @RequestBody ChangePriceRequest request) {
        return AttractionResponse.from(catalog.changePrice(new AttractionId(id), request.price()));
    }

    /** Zakup: zwraca "paragon" (migawkę oferty). */
    @PostMapping("/{id}/purchases")
    public ResponseEntity<SnapshotResponse> buy(@PathVariable("id") UUID id, @RequestBody PurchaseRequest request) {
        if (request.versionSeen() == null) {
            throw new IllegalArgumentException("Pole versionSeen jest wymagane");
        }
        Snapshot snapshot = catalog.buy(new AttractionId(id), request.versionSeen(), request.features(), request.date());
        return ResponseEntity.status(HttpStatus.CREATED).body(SnapshotResponse.from(snapshot));
    }

    private static List<FeatureType> toFeatureTypes(Map<String, List<String>> features) {
        if (features == null) {
            return List.of();
        }
        return features.entrySet().stream()
                .map(e -> new FeatureType(e.getKey(), e.getValue() == null ? null : new HashSet<>(e.getValue())))
                .toList();
    }
}
