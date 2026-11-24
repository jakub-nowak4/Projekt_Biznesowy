package pl.wycieczki.product.api;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import pl.wycieczki.product.api.PackageDtos.CreatePackageRequest;
import pl.wycieczki.product.api.PackageDtos.PackageResponse;
import pl.wycieczki.product.api.PurchaseDtos.GroupDto;
import pl.wycieczki.product.api.PurchaseDtos.TripPurchaseRequest;
import pl.wycieczki.product.api.PurchaseDtos.TripSnapshotResponse;
import pl.wycieczki.product.domain.PackageId;
import pl.wycieczki.product.domain.TourPackage;
import pl.wycieczki.product.domain.TripSnapshot;
import pl.wycieczki.product.service.CatalogService;
import pl.wycieczki.product.service.PackageService;

import java.net.URI;
import java.util.List;
import java.util.UUID;

/** REST API pakietów wycieczek. */
@RestController
@RequestMapping("/api/packages")
public class PackageController {

    private final PackageService packages;
    private final CatalogService catalog;

    public PackageController(PackageService packages, CatalogService catalog) {
        this.packages = packages;
        this.catalog = catalog;
    }

    @GetMapping
    public List<PackageResponse> list() {
        return packages.findAll().stream().map(this::toResponse).toList();
    }

    @GetMapping("/{id}")
    public PackageResponse get(@PathVariable("id") UUID id) {
        return toResponse(packages.get(new PackageId(id)));
    }

    @PostMapping
    public ResponseEntity<PackageResponse> create(@RequestBody CreatePackageRequest request) {
        TourPackage created = packages.create(request.name(), request.discountPercent(), request.groupsToDomain());
        return ResponseEntity.created(URI.create("/api/packages/" + created.id())).body(toResponse(created));
    }

    /** Zakup pakietu: wybrane atrakcje (zgodnie z grupami składników) + grupa zwiedzająca. */
    @PostMapping("/{id}/purchases")
    public ResponseEntity<TripSnapshotResponse> buy(@PathVariable("id") UUID id,
                                                    @RequestBody TripPurchaseRequest request) {
        TripSnapshot snapshot = packages.buy(new PackageId(id), request.orders(), GroupDto.required(request.group()),
                request.purchaseDate());
        return ResponseEntity.status(HttpStatus.CREATED).body(TripSnapshotResponse.from(snapshot));
    }

    private PackageResponse toResponse(TourPackage p) {
        return PackageResponse.from(p, catalog::get);
    }
}
