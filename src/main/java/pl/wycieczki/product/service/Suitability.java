package pl.wycieczki.product.service;

import pl.wycieczki.product.domain.Attraction;

import java.util.List;

/** Wynik dopasowania atrakcji do grupy: lista problemów, pusta = atrakcja pasuje. */
public record Suitability(Attraction attraction, List<String> problems) {

    public boolean suitable() {
        return problems.isEmpty();
    }
}
