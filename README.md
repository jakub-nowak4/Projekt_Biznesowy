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

Po starcie otwórz w przeglądarce http://localhost:8080/api/attractions – zobaczysz przykładowe atrakcje.

## Struktura

```
src/main/java/pl/wycieczki/
├── WycieczkiApplication.java        start aplikacji
├── config/                          zegar (Clock) i dane przykładowe
└── product/
    ├── domain/       archetyp Product – czysta Java, cała logika i reguły
    ├── repository/   przechowywanie atrakcji, pakietów i relacji (w pamięci, bez bazy)
    ├── service/      CatalogService (katalog) i PackageService (pakiety)
    └── api/          REST: kontrolery, obiekty JSON (DTO), obsługa błędów
```

Zasada: **reguły biznesowe są tylko w `domain`**. Serwis wczytuje obiekt, wywołuje jego metodę i zapisuje. Kontroler tylko tłumaczy HTTP na wywołania serwisu.

## Klasy archetypu

| Klasa | Rola w archetypie | Za co odpowiada |
|---|---|---|
| `AttractionId` | ProductIdentifier | unikalna, niezmienna tożsamość |
| `Attraction` | ProductType | opis tego, co sprzedajemy; drzewo wersji, status, okres sprzedaży i oferowania; reguły pojedynczej atrakcji |
| `VersionTree` | – | **drzewo** wersji: każda wersja ma rodzica, z jednej wersji może wyjść kilka gałęzi; jedna wersja jest bieżąca |
| `Version` | – | niezmienne warunki oferty (nazwa, **czas trwania**, cena, cechy, wymagania); zmiana = nowa wersja |
| `FeatureType` | FeatureType | cecha do wyboru z dozwolonymi wartościami (np. język) |
| `Requirement` | – | wymaganie wobec grupy: wiek, wzrost, niepełnosprawność, liczebność, opieka dorosłego |
| `VisitorGroup`, `Participant`, `Need` | – | grupa zwiedzająca i jej **możliwości**: wiek, wzrost, potrzeby, dzienny limit zwiedzania |
| `SalesPeriod` | – | kiedy można **kupić** bilet: `[od, do)` |
| `OfferingPeriod` | – | kiedy atrakcja **się odbywa**: daty, dni tygodnia, godziny otwarcia |
| `Status` | – | cykl życia: `DRAFT`, `ACTIVE`, `WITHDRAWN` |
| `AttractionRelations`, `RelationType` | ProductRelationship | relacje między atrakcjami: `REQUIRES` (asymetryczna), `EXCLUDES`, `COMPLEMENTS` |
| `TourPackage`, `ComponentGroup` | PackageType | pakiet wycieczek złożony z grup składników („wybierz 1 z 2”), z rabatem |
| `Trip` | – | zakup kilku atrakcji razem: pakiet, relacje, plan dnia (nakładanie, dzienny limit grupy) |
| `Snapshot` | ProductInstance | „paragon” za atrakcję: kopia oferty z chwili zakupu |
| `TripSnapshot` | PackageInstance | „paragon” za wycieczkę / pakiet: migawki atrakcji + cena po rabacie |
| `CatalogService` | ProductCatalog | atrakcje, wersje, relacje, zakupy |
| `PackageService` | – | pakiety: tworzenie i zakup |

## Najważniejsze pojęcia

### Wersjonowanie jako drzewo

Wersja nie jest już elementem listy, tylko węzłem drzewa – zna swojego rodzica (`parent`).
Dzięki temu można np. z wersji 1 utworzyć osobny wariant zimowy, nie gubiąc wariantu z podwyżką:

```
v1  50 zł
├── v2  65 zł            (PUT /price – dziecko bieżącej wersji)
└── v3  40 zł, 45 min    (POST /versions z basedOn: 1 – nowa gałąź)
    └── v4  45 zł
```

Bieżąca (sprzedawana) jest dokładnie jedna wersja; można ją przełączyć na dowolną z drzewa (`/versions/{n}/activate`). Pola, których nowa wersja nie zmienia, są dziedziczone z rodzica. Rodzic ma zawsze mniejszy numer, więc drzewo nie może mieć cykli.

### Czas trwania ≠ okres oferowania ≠ okres sprzedaży

| Pojęcie | Gdzie | Sprawdzane z | Przykład (park linowy) |
|---|---|---|---|
| czas trwania | `Version.duration` | godziną rozpoczęcia | 2 h |
| okres oferowania | `OfferingPeriod` | **datą wizyty** (`visitDate`, `startTime`) | 1.04–1.11.2027, 10:00–19:00 |
| okres sprzedaży | `SalesPeriod` | **datą zakupu** (`purchaseDate`) | od 1.01.2026 |

Bilet na park linowy można więc kupić w grudniu, ale tylko na wizytę od kwietnia, i tylko tak, żeby 2 h zwiedzania zmieściły się w godzinach otwarcia. Wersja dłuższa niż godziny otwarcia zostanie odrzucona.

### Możliwości grupy i wymagania atrakcji

Zakup jest zawsze dla **grupy** (`group`): lista uczestników (wiek, wzrost, potrzeby, np. `WHEELCHAIR`) i opcjonalnie `maxDailyMinutes` – ile grupa da radę zwiedzać jednego dnia. Cena jest za osobę.

Atrakcja ma wymagania (`requirements`): `minAge`, `maxAge`, `minHeightCm`, `minGroupSize`/`maxGroupSize`, `notAdaptedFor` (np. `["WHEELCHAIR"]`), `adultSupervisionUnderAge` (dzieci tylko z dorosłym). Wszystkie naruszenia zgłaszane są naraz w polu `violations`. `POST /api/attractions/suitability` pokazuje, co pasuje danej grupie, a co nie i dlaczego.

### Relacje między atrakcjami

| Typ | Symetryczna? | Działanie |
|---|---|---|
| `REQUIRES` | **nie** | A można kupić tylko razem z B; B można kupić samo. Działa przechodnio. |
| `EXCLUDES` | tak | A i B nie mogą być w jednej wycieczce |
| `COMPLEMENTS` | tak | tylko rekomendacja |

Przykład z danych: **Kolacja w Komnacie Solnej wymaga Kopalni**, ale Kopalnia nie wymaga Kolacji. Od strony kolacji relacja to „wymaga”, od strony kopalni „jest wymagana przez”. Graf odrzuca relacje sprzeczne (np. A wymaga B, a B wyklucza A – także pośrednio).

### Pakiety wycieczek

Pakiet składa się z **grup składników** – z każdej klient wybiera od `min` do `max` atrakcji:

```
Kraków w jeden dzień (-10%)
  Zwiedzanie   Wawel                min 1, max 1  (obowiązkowo)
  Popołudnie   Kopalnia | Jarmark   min 1, max 1  (wybierz jedną)
  Wieczór      Kolacja              min 0, max 1  (opcjonalnie)
```

Przy zakupie pakietu (i każdej wycieczki) obowiązują: grupy składników, relacje (Jarmark + Kolacja zostanie odrzucone), reguły każdej atrakcji, brak nakładania się atrakcji tego samego dnia oraz dzienny limit grupy. Pakietu, którego opcji nie dałoby się kupić (np. kolacja bez kopalni w pakiecie), nie można utworzyć.

## REST API

**Atrakcje**

| Metoda | Adres | Co robi |
|---|---|---|
| GET | `/api/attractions` | wszystkie atrakcje |
| GET | `/api/attractions?sellableOn=2026-12-01` | na które można tego dnia **kupić** bilet |
| GET | `/api/attractions?offeredOn=2026-12-01` | które tego dnia **się odbywają** |
| GET | `/api/attractions/{id}` | jedna atrakcja |
| POST | `/api/attractions` | nowa atrakcja (DRAFT) |
| POST | `/api/attractions/{id}/publish` | DRAFT → ACTIVE |
| POST | `/api/attractions/{id}/withdraw` | ACTIVE → WITHDRAWN |
| POST | `/api/attractions/{id}/restore` | WITHDRAWN → ACTIVE z nowym okresem sprzedaży |
| PUT | `/api/attractions/{id}/offering` | zmiana okresu oferowania |
| POST | `/api/attractions/{id}/purchases` | zakup dla grupy, zwraca „paragon” |
| POST | `/api/attractions/suitability` | dopasowanie atrakcji do grupy |
| GET | `/api/attractions/{id}/relations` | relacje widziane od strony atrakcji |

**Wersje**

| Metoda | Adres | Co robi |
|---|---|---|
| GET | `/api/attractions/{id}/versions` | wszystkie wersje płasko (z `parent` i `current`) |
| GET | `/api/attractions/{id}/versions/tree` | wersje jako drzewo |
| PUT | `/api/attractions/{id}/price` | zmiana ceny = nowe dziecko bieżącej wersji |
| POST | `/api/attractions/{id}/versions` | nowa gałąź z dowolnej wersji (`basedOn`) |
| POST | `/api/attractions/{id}/versions/{n}/activate` | sprzedawaj wersję `n` |

**Relacje, wycieczki, pakiety**

| Metoda | Adres | Co robi |
|---|---|---|
| GET / POST | `/api/relations` | lista / nowa relacja |
| DELETE | `/api/relations?from=…&to=…&type=REQUIRES` | usunięcie relacji |
| POST | `/api/trips/purchases` | zakup kilku atrakcji razem (bez rabatu) |
| GET / POST | `/api/packages` | lista / nowy pakiet |
| GET | `/api/packages/{id}` | pakiet z grupami i bieżącymi cenami |
| POST | `/api/packages/{id}/purchases` | zakup pakietu |

Przykład zakupu:
```json
POST /api/attractions/{id}/purchases
{
  "versionSeen": 1,
  "features": { "język": "PL" },
  "group": { "participants": [ { "age": 40, "heightCm": 180 }, { "age": 9, "heightCm": 135 } ] },
  "purchaseDate": "2026-12-01",
  "visitDate": "2026-12-05",
  "startTime": "10:00"
}
```
`purchaseDate` domyślnie dzisiaj, `visitDate` domyślnie = `purchaseDate`, `startTime` opcjonalne. `versionSeen` to wersja, którą klient widział w koszyku.

**Błędy** (format ProblemDetail, pole `detail` zawiera opis po polsku, przy 409 dodatkowo lista `violations`):

| Kod | Kiedy |
|---|---|
| 400 Bad Request | złe dane, np. pusta nazwa, ujemna cena, brak grupy |
| 404 Not Found | nie ma atrakcji / pakietu o takim ID |
| 409 Conflict | złamana reguła: szkic, wycofana, poza okresem, zmieniona wersja, zły język, grupa nie spełnia wymagań, brak wymaganej atrakcji, nakładanie się, sprzeczne relacje |

## Pokaz krok po kroku

Plik **`requests.http`** zawiera cały scenariusz w pięciu częściach: (A) cykl życia i drzewo wersji, (B) czas trwania vs oferowanie vs sprzedaż, (C) możliwości grupy, (D) relacje z asymetryczną zależnością, (E) pakiety. W IntelliJ otwórz go i klikaj zielone strzałki po kolei – pierwsze żądanie zapamiętuje ID przykładowych atrakcji. Te same scenariusze sprawdzają testy `AttractionApiTest` i `PackageAndRelationApiTest`.

Dane przykładowe ładowane przy starcie:
- **Wawel z przewodnikiem** – wt–nd 9:30–17:00, grupa do 30 osób, język PL/EN,
- **Jarmark świąteczny** – sprzedaż i oferowanie tylko 20.11–23.12.2026,
- **Kopalnia Soli Wieliczka** – codziennie 8:00–19:00, nieprzystosowana dla wózków, dzieci poniżej 16 lat tylko z dorosłym,
- **Kolacja w Komnacie Solnej** – pt–sob 18:00–22:00, od 18 lat, **wymaga Kopalni**,
- **Park linowy** – bilety od 2026, działa 1.04–31.10.2027; od 8 lat, od 130 cm, grupa do 12 osób,
- **Fabryka Schindlera** – szkic (nie można kupić),
- pakiet **Kraków w jeden dzień** (-10%), relacja Wawel ↔ Jarmark „uzupełnia się”.

## Diagramy UML

Źródła PlantUML w `docs/uml/`:

1. `1-klasy-domena.puml` – klasy archetypu
2. `2-architektura.puml` – warstwy aplikacji Spring
3. `3-stany.puml` – cykl życia atrakcji
4. `4-sekwencja-zakupu.puml` – przebieg zakupu przez REST
5. `5-drzewo-wersji.puml` – przykład drzewa wersji (diagram obiektów)
6. `6-relacje-pakiety.puml` – relacje między atrakcjami i pakiet (diagram obiektów)

## Poza zakresem prototypu

Baza danych (dane znikają po restarcie), cenniki i promocje poza rabatem pakietu (Pricing), limity miejsc na dany termin (Inventory), klienci (Party), zapisywanie zamówień (Ordering), logowanie użytkowników.
