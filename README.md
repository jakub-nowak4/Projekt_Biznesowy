# Katalog atrakcji – archetyp Product (Spring Boot)

Prototyp modułu **Product** dla aplikacji do organizowania wycieczek, wystawiony jako REST API.

> **Idea archetypu:** oddzielamy opis tego, co sprzedajemy (typ produktu), od tego, co klient faktycznie kupił (egzemplarz / „paragon”).

## Wymagania

- **JDK 21** lub nowszy
- **Maven** (albo IntelliJ IDEA, która ma Mavena wbudowanego)
- Spring Boot **4.1.1** pobiera się automatycznie przy pierwszym buildzie

## Uruchomienie

**IntelliJ:** File → Open → wybierz ten folder → poczekaj, aż Maven pobierze zależności → uruchom `WycieczkiApplication`.

**Terminal:**
```
mvn spring-boot:run      # start aplikacji na http://localhost:8080
mvn test                 # testy (domena + API)
```

Po starcie otwórz w przeglądarce http://localhost:8080/api/attractions – zobaczysz 3 przykładowe atrakcje.

## Struktura

```
src/main/java/pl/wycieczki/
├── WycieczkiApplication.java        start aplikacji
├── config/                          zegar (Clock) i dane przykładowe
└── product/
    ├── domain/       archetyp Product – czysta Java, cała logika i reguły
    ├── repository/   przechowywanie atrakcji (w pamięci, bez bazy)
    ├── service/      CatalogService – katalog, wejście do modułu
    └── api/          REST: kontroler, obiekty JSON (DTO), obsługa błędów
```

Zasada: **reguły biznesowe są tylko w `domain`**. Serwis wczytuje atrakcję, wywołuje jej metodę i zapisuje. Kontroler tylko tłumaczy HTTP na wywołania serwisu.

## Klasy archetypu

| Klasa | Rola w archetypie | Za co odpowiada |
|---|---|---|
| `AttractionId` | ProductIdentifier | unikalna, niezmienna tożsamość |
| `Attraction` | ProductType | opis tego, co sprzedajemy; wersje, status, okres sprzedaży; pilnuje reguł |
| `Version` | – | niezmienne warunki oferty (nazwa, czas, cena, cechy); zmiana = nowa wersja |
| `FeatureType` | FeatureType | cecha do wyboru z dozwolonymi wartościami (np. język) |
| `SalesPeriod` | – | kiedy można kupić: `[od, do)`, brak końca = bezterminowo |
| `Status` | – | cykl życia: `DRAFT`, `ACTIVE`, `WITHDRAWN` |
| `Snapshot` | ProductInstance | „paragon”: kopia oferty z chwili zakupu |
| `CatalogService` | ProductCatalog | dodawanie, wyszukiwanie, operacje na atrakcjach |

## REST API

| Metoda | Adres | Co robi |
|---|---|---|
| GET | `/api/attractions` | wszystkie atrakcje |
| GET | `/api/attractions?sellableOn=2026-12-01` | do kupienia danego dnia |
| GET | `/api/attractions/{id}` | jedna atrakcja |
| GET | `/api/attractions/{id}/versions` | historia wersji |
| POST | `/api/attractions` | nowa atrakcja (DRAFT) |
| POST | `/api/attractions/{id}/publish` | DRAFT → ACTIVE |
| POST | `/api/attractions/{id}/withdraw` | ACTIVE → WITHDRAWN |
| POST | `/api/attractions/{id}/restore` | WITHDRAWN → ACTIVE z nowym okresem |
| PUT | `/api/attractions/{id}/price` | zmiana ceny = nowa wersja |
| POST | `/api/attractions/{id}/purchases` | zakup, zwraca „paragon” |

Przykład zakupu:
```json
POST /api/attractions/{id}/purchases
{ "versionSeen": 1, "features": { "język": "PL" }, "date": "2026-12-01" }
```
`date` jest opcjonalne (domyślnie dzisiaj). `versionSeen` to wersja, którą klient widział w koszyku.

**Błędy** (format ProblemDetail, pole `detail` zawiera opis po polsku):

| Kod | Kiedy |
|---|---|
| 400 Bad Request | złe dane, np. pusta nazwa, ujemna cena |
| 404 Not Found | nie ma atrakcji o takim ID |
| 409 Conflict | złamana reguła: szkic, wycofana, poza okresem, zmieniona wersja, zły język |

## Pokaz krok po kroku

Plik **`requests.http`** zawiera cały scenariusz (Anna kupuje za 50 zł, cena rośnie, Bartek dostaje 409 ze starą wersją, wycofanie, przywrócenie). W IntelliJ otwórz go i klikaj zielone strzałki po kolei. Ten sam scenariusz sprawdza test `AttractionApiTest`.

Dane przykładowe ładowane przy starcie:
- **Wawel z przewodnikiem** – aktywna, bezterminowo, język PL/EN,
- **Jarmark świąteczny** – aktywna, tylko od 20.11 do 23.12.2026,
- **Kopalnia Soli Wieliczka** – szkic (nie można kupić).

## Diagramy UML

Źródła PlantUML w `docs/uml/`:

1. `1-klasy-domena.puml` – klasy archetypu
2. `2-architektura.puml` – warstwy aplikacji Spring
3. `3-stany.puml` – cykl życia atrakcji
4. `4-sekwencja-zakupu.puml` – przebieg zakupu przez REST

## Poza zakresem prototypu

Baza danych (dane znikają po restarcie), pakiety wycieczek, cenniki i promocje (Pricing), terminy i miejsca (Inventory), klienci (Party), zapisywanie zamówień (Ordering), logowanie użytkowników.
