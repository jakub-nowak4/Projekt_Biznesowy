package pl.wycieczki.product.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;

/**
 * [Archetyp: PackageInstance] "Paragon" za całą wycieczkę albo pakiet: migawki wszystkich
 * atrakcji z chwili zakupu oraz cena po rabacie. Późniejsze zmiany atrakcji ani pakietu
 * go nie dotyczą.
 *
 * @param packageId   pakiet, z którego kupiono; null dla wycieczki złożonej samodzielnie
 * @param packageName nazwa pakietu w chwili zakupu; null jak wyżej
 */
public record TripSnapshot(PackageId packageId, String packageName, List<Snapshot> items, LocalDate boughtOn,
                           BigDecimal subtotal, BigDecimal discountPercent, BigDecimal total) {

    public TripSnapshot {
        items = List.copyOf(items);
    }

    static TripSnapshot of(TourPackage tourPackage, List<Snapshot> items, LocalDate boughtOn) {
        BigDecimal subtotal = items.stream().map(Snapshot::totalPrice).reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.UNNECESSARY);
        BigDecimal discount = tourPackage == null ? BigDecimal.ZERO.setScale(2) : tourPackage.discountPercent();
        BigDecimal total = subtotal.multiply(BigDecimal.valueOf(100).subtract(discount))
                .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
        return new TripSnapshot(tourPackage == null ? null : tourPackage.id(),
                tourPackage == null ? null : tourPackage.name(), items, boughtOn, subtotal, discount, total);
    }
}
