package pl.wycieczki.product.api;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import pl.wycieczki.product.api.PurchaseDtos.GroupDto;
import pl.wycieczki.product.api.PurchaseDtos.TripPurchaseRequest;
import pl.wycieczki.product.api.PurchaseDtos.TripSnapshotResponse;
import pl.wycieczki.product.domain.TripSnapshot;
import pl.wycieczki.product.service.CatalogService;

/** REST API wycieczki złożonej samodzielnie (kilka atrakcji naraz, bez pakietu i bez rabatu). */
@RestController
@RequestMapping("/api/trips")
public class TripController {

    private final CatalogService catalog;

    public TripController(CatalogService catalog) {
        this.catalog = catalog;
    }

    @PostMapping("/purchases")
    public ResponseEntity<TripSnapshotResponse> buy(@RequestBody TripPurchaseRequest request) {
        TripSnapshot snapshot = catalog.buyTrip(request.orders(), GroupDto.required(request.group()),
                request.purchaseDate(), null);
        return ResponseEntity.status(HttpStatus.CREATED).body(TripSnapshotResponse.from(snapshot));
    }
}
