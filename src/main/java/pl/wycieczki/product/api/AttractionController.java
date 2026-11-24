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
import pl.wycieczki.product.api.AttractionDtos.NewVersionRequest;
import pl.wycieczki.product.api.AttractionDtos.OfferingDto;
import pl.wycieczki.product.api.AttractionDtos.RestoreRequest;
import pl.wycieczki.product.api.AttractionDtos.VersionNodeResponse;
import pl.wycieczki.product.api.AttractionDtos.VersionResponse;
import pl.wycieczki.product.api.PurchaseDtos.GroupDto;
import pl.wycieczki.product.api.PurchaseDtos.PurchaseRequest;
import pl.wycieczki.product.api.PurchaseDtos.SnapshotResponse;
import pl.wycieczki.product.api.PurchaseDtos.SuitabilityRequest;
import pl.wycieczki.product.api.PurchaseDtos.SuitabilityResponse;
import pl.wycieczki.product.api.RelationDtos.RelatedResponse;
import pl.wycieczki.product.domain.Attraction;
import pl.wycieczki.product.domain.AttractionId;
import pl.wycieczki.product.domain.OfferingPeriod;
import pl.wycieczki.product.domain.SalesPeriod;
import pl.wycieczki.product.domain.Snapshot;
import pl.wycieczki.product.domain.Version;
import pl.wycieczki.product.domain.VersionChanges;
import pl.wycieczki.product.service.CatalogService;

import java.net.URI;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static pl.wycieczki.product.api.AttractionDtos.minutes;
import static pl.wycieczki.product.api.AttractionDtos.toFeatureTypes;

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

    // ---------------------------------------------------------------- odczyt

    /**
     * Wszystkie atrakcje albo:
     * ?sellableOn=2026-12-01 – na które można tego dnia KUPIĆ bilet,
     * ?offeredOn=2026-12-01  – które tego dnia SIĘ ODBYWAJĄ.
     */
    @GetMapping
    public List<AttractionResponse> list(
            @RequestParam(name = "sellableOn", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate sellableOn,
            @RequestParam(name = "offeredOn", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate offeredOn) {
        List<Attraction> attractions = catalog.findAll();
        if (sellableOn != null) {
            attractions = attractions.stream().filter(a -> a.isSellable(sellableOn)).toList();
        }
        if (offeredOn != null) {
            List<Attraction> offered = catalog.findOfferedOn(offeredOn);
            attractions = attractions.stream().filter(offered::contains).toList();
        }
        return attractions.stream().map(AttractionResponse::from).toList();
    }

    @GetMapping("/{id}")
    public AttractionResponse get(@PathVariable("id") UUID id) {
        return AttractionResponse.from(catalog.get(new AttractionId(id)));
    }

    /** Wszystkie wersje płasko, każda z numerem rodzica (parent) i flagą current. */
    @GetMapping("/{id}/versions")
    public List<VersionResponse> versions(@PathVariable("id") UUID id) {
        Attraction attraction = catalog.get(new AttractionId(id));
        return attraction.versions().stream().map(v -> VersionResponse.from(attraction, v)).toList();
    }

    /** Wersje jako drzewo: korzeń (wersja 1) z zagnieżdżonymi gałęziami. */
    @GetMapping("/{id}/versions/tree")
    public VersionNodeResponse versionTree(@PathVariable("id") UUID id) {
        Attraction attraction = catalog.get(new AttractionId(id));
        return VersionNodeResponse.from(attraction.versionTree(), attraction.versionTree().root());
    }

    /** Relacje atrakcji widziane od jej strony, np. "wymaga: Kopalnia" albo "jest wymagana przez: Kolacja". */
    @GetMapping("/{id}/relations")
    public List<RelatedResponse> relations(@PathVariable("id") UUID id) {
        AttractionId attractionId = new AttractionId(id);
        return catalog.relationsOf(attractionId).stream()
                .map(r -> RelatedResponse.from(attractionId, r, catalog::nameOf)).toList();
    }

    /** Które aktywne atrakcje pasują do grupy (wiek, wzrost, potrzeby, czas), a które nie i dlaczego. */
    @PostMapping("/suitability")
    public List<SuitabilityResponse> suitability(@RequestBody SuitabilityRequest request) {
        return catalog.suitabilityFor(GroupDto.required(request.group()), request.visitDate()).stream()
                .map(SuitabilityResponse::from).toList();
    }

    // ---------------------------------------------------------------- zmiany

    @PostMapping
    public ResponseEntity<AttractionResponse> create(@RequestBody CreateAttractionRequest request) {
        if (request.durationMinutes() == null) {
            throw new IllegalArgumentException("Pole durationMinutes jest wymagane");
        }
        Version first = Version.first(request.name(), minutes(request.durationMinutes()), request.price(),
                toFeatureTypes(request.features()),
                request.requirements() == null ? List.of() : request.requirements().toDomain());
        OfferingPeriod offering = request.offering() == null ? OfferingPeriod.always() : request.offering().toDomain();
        Attraction created = catalog.create(first, new SalesPeriod(request.salesFrom(), request.salesTo()), offering);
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

    /** Zmiana okresu oferowania (daty, dni, godziny otwarcia). Nie tworzy nowej wersji. */
    @PutMapping("/{id}/offering")
    public AttractionResponse changeOffering(@PathVariable("id") UUID id, @RequestBody OfferingDto request) {
        return AttractionResponse.from(catalog.changeOffering(new AttractionId(id), request.toDomain()));
    }

    // ---------------------------------------------------------------- wersje (drzewo)

    /** Zmiana ceny = nowa wersja-dziecko bieżącej, od razu bieżąca. */
    @PutMapping("/{id}/price")
    public AttractionResponse changePrice(@PathVariable("id") UUID id, @RequestBody ChangePriceRequest request) {
        return AttractionResponse.from(catalog.changePrice(new AttractionId(id), request.price()));
    }

    /** Nowa gałąź: wersja-dziecko dowolnej wersji (basedOn). Pola pominięte są dziedziczone. */
    @PostMapping("/{id}/versions")
    public ResponseEntity<VersionResponse> newVersion(@PathVariable("id") UUID id,
                                                      @RequestBody NewVersionRequest request) {
        AttractionId attractionId = new AttractionId(id);
        int base = request.basedOn() != null ? request.basedOn() : catalog.get(attractionId).current().number();
        VersionChanges changes = new VersionChanges(request.name(), minutes(request.durationMinutes()),
                request.price(), toFeatureTypes(request.features()),
                request.requirements() == null ? null : request.requirements().toDomain());
        boolean activate = request.activate() == null || request.activate();
        Version created = catalog.deriveVersion(attractionId, base, changes, activate);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(VersionResponse.from(catalog.get(attractionId), created));
    }

    /** Przełącza sprzedaż na wskazaną wersję z drzewa. */
    @PostMapping("/{id}/versions/{number}/activate")
    public AttractionResponse activate(@PathVariable("id") UUID id, @PathVariable("number") int number) {
        return AttractionResponse.from(catalog.activateVersion(new AttractionId(id), number));
    }

    // ---------------------------------------------------------------- zakup

    /** Zakup jednej atrakcji dla grupy: zwraca "paragon" (migawkę oferty). */
    @PostMapping("/{id}/purchases")
    public ResponseEntity<SnapshotResponse> buy(@PathVariable("id") UUID id, @RequestBody PurchaseRequest request) {
        if (request.versionSeen() == null) {
            throw new IllegalArgumentException("Pole versionSeen jest wymagane");
        }
        Snapshot snapshot = catalog.buy(new AttractionId(id), request.versionSeen(), request.features(),
                GroupDto.required(request.group()), request.purchaseDate(), request.visitDate(), request.startTime());
        return ResponseEntity.status(HttpStatus.CREATED).body(SnapshotResponse.from(snapshot));
    }
}
