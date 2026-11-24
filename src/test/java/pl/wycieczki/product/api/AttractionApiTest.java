package pl.wycieczki.product.api;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.nio.charset.StandardCharsets;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Test całej aplikacji przez REST API: ten sam scenariusz, który pokazujemy na prezentacji. */
@SpringBootTest
class AttractionApiTest {

    static final String API = "/api/attractions";
    static final String TWO_ADULTS = """
            {"participants": [{"age": 30, "heightCm": 180}, {"age": 32, "heightCm": 165}]}""";

    @Autowired
    WebApplicationContext context;

    MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).build();
    }

    String create(String json) throws Exception {
        String body = mvc.perform(post(API).contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.status").value("DRAFT"))
                .andExpect(jsonPath("$.current.number").value(1))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        return JsonPath.read(body, "$.id");
    }

    String createCruise() throws Exception {
        return create("""
                {"name": "Rejs po rzece", "durationMinutes": 60, "price": 50,
                 "features": {"język": ["PL", "EN"]}, "salesFrom": "2027-03-01"}
                """);
    }

    ResultActions buy(String id, String json) throws Exception {
        return mvc.perform(post(API + "/" + id + "/purchases").contentType(MediaType.APPLICATION_JSON).content(json));
    }

    String purchase(int versionSeen, String language) {
        return """
                {"versionSeen": %d, "features": {"język": "%s"}, "group": %s, "purchaseDate": "2027-03-01"}
                """.formatted(versionSeen, language, TWO_ADULTS);
    }

    @Test
    void fullScenario() throws Exception {
        String id = createCruise();
        String url = API + "/" + id;

        // 1. Szkicu nie można kupić
        buy(id, purchase(1, "PL"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value(containsString("DRAFT")));

        // 2. Publikacja i zakup wersji 1 ("paragon Anny") – cena za osobę × 2 osoby
        mvc.perform(post(url + "/publish"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"));
        buy(id, purchase(1, "PL"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.version").value(1))
                .andExpect(jsonPath("$.unitPrice").value(50.0))
                .andExpect(jsonPath("$.participants").value(2))
                .andExpect(jsonPath("$.totalPrice").value(100.0));

        // 3. Zmiana ceny tworzy wersję 2 (dziecko wersji 1)
        mvc.perform(put(url + "/price").contentType(MediaType.APPLICATION_JSON).content("{\"price\": 65}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.versionCount").value(2))
                .andExpect(jsonPath("$.current.price").value(65.0))
                .andExpect(jsonPath("$.current.parent").value(1));

        // 4. Koszyk ze starą wersją jest odrzucany z informacją o zmianie
        buy(id, purchase(1, "PL"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value(containsString("50.00 -> 65.00")));

        // 5. Niedozwolony język
        buy(id, purchase(2, "DE"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value(containsString("DE")));

        // 6. Stara wersja nadal istnieje
        mvc.perform(get(url + "/versions"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].price").value(50.0))
                .andExpect(jsonPath("$[1].current").value(true));

        // 7. Filtr "do kupienia w danym dniu"
        mvc.perform(get(API).param("sellableOn", "2027-03-01"))
                .andExpect(jsonPath("$[*].current.name").value(hasItem("Rejs po rzece")));
        mvc.perform(get(API).param("sellableOn", "2027-02-28"))
                .andExpect(jsonPath("$[*].current.name").value(not(hasItem("Rejs po rzece"))));

        // 8. Wycofanej nie można kupić, ale nadal jest w katalogu
        mvc.perform(post(url + "/withdraw")).andExpect(status().isOk());
        buy(id, purchase(2, "PL")).andExpect(status().isConflict());
        mvc.perform(get(url))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("WITHDRAWN"));

        // 9. Przywrócenie z nowym okresem
        mvc.perform(post(url + "/restore").contentType(MediaType.APPLICATION_JSON).content("{\"salesFrom\": \"2027-06-01\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.salesFrom").value("2027-06-01"));
    }

    @Test
    void versionsFormATree() throws Exception {
        String id = createCruise();
        String url = API + "/" + id;
        mvc.perform(post(url + "/publish")).andExpect(status().isOk());
        mvc.perform(put(url + "/price").contentType(MediaType.APPLICATION_JSON).content("{\"price\": 65}"))
                .andExpect(status().isOk());

        // gałąź z wersji 1 (a nie z bieżącej 2), bez aktywacji
        mvc.perform(post(url + "/versions").contentType(MediaType.APPLICATION_JSON).content("""
                        {"basedOn": 1, "name": "Rejs zimowy", "durationMinutes": 45, "price": 40, "activate": false}
                        """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.number").value(3))
                .andExpect(jsonPath("$.parent").value(1))
                .andExpect(jsonPath("$.current").value(false))
                .andExpect(jsonPath("$.features['język']", hasSize(2)));

        mvc.perform(get(url + "/versions/tree"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.number").value(1))
                .andExpect(jsonPath("$.children", hasSize(2)))
                .andExpect(jsonPath("$.children[0].number").value(2))
                .andExpect(jsonPath("$.children[0].current").value(true))
                .andExpect(jsonPath("$.children[1].name").value("Rejs zimowy"));

        mvc.perform(post(url + "/versions/3/activate"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.current.number").value(3));
        buy(id, purchase(3, "EN"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.unitPrice").value(40.0))
                .andExpect(jsonPath("$.durationMinutes").value(45));

        mvc.perform(post(url + "/versions").contentType(MediaType.APPLICATION_JSON).content("{\"basedOn\": 3}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value(containsString("nie zmienia")));
    }

    @Test
    void offeringIsSeparateFromSalesAndDuration() throws Exception {
        String id = create("""
                {"name": "Park linowy testowy", "durationMinutes": 120, "price": 70, "salesFrom": "2027-01-01",
                 "offering": {"from": "2027-04-01", "to": "2027-11-01", "opensAt": "10:00", "closesAt": "19:00"},
                 "requirements": {"minAge": 8, "minHeightCm": 130, "notAdaptedFor": ["WHEELCHAIR"]}}
                """);
        mvc.perform(post(API + "/" + id + "/publish")).andExpect(status().isOk())
                .andExpect(jsonPath("$.offering.opensAt").exists())
                .andExpect(jsonPath("$.current.requirements.descriptions", hasSize(3)));

        // bilet kupiony w styczniu na styczeń – sprzedaż trwa, ale park nie działa
        buy(id, """
                {"versionSeen": 1, "group": %s, "purchaseDate": "2027-01-10"}
                """.formatted(TWO_ADULTS))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value(containsString("nie odbywa się")));

        // 18:00 + 2 h = 20:00 > zamknięcie 19:00
        buy(id, """
                {"versionSeen": 1, "group": %s, "purchaseDate": "2027-01-10", "visitDate": "2027-05-05", "startTime": "18:00"}
                """.formatted(TWO_ADULTS))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value(containsString("godzinach otwarcia")));

        // grupa nie spełnia wymagań: dziecko za małe i osoba na wózku -> wszystkie naruszenia naraz
        buy(id, """
                {"versionSeen": 1, "purchaseDate": "2027-01-10", "visitDate": "2027-05-05",
                 "group": {"participants": [{"age": 6, "heightCm": 110}, {"age": 40, "heightCm": 175, "needs": ["WHEELCHAIR"]}]}}
                """)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.violations", hasSize(3)));

        buy(id, """
                {"versionSeen": 1, "group": %s, "purchaseDate": "2027-01-10", "visitDate": "2027-05-05", "startTime": "10:00"}
                """.formatted(TWO_ADULTS))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.boughtOn").value("2027-01-10"))
                .andExpect(jsonPath("$.visitDate").value("2027-05-05"))
                .andExpect(jsonPath("$.totalPrice").value(140.0));

        mvc.perform(get(API).param("offeredOn", "2027-05-05"))
                .andExpect(jsonPath("$[*].current.name").value(hasItem("Park linowy testowy")));
        mvc.perform(get(API).param("offeredOn", "2027-01-10"))
                .andExpect(jsonPath("$[*].current.name").value(not(hasItem("Park linowy testowy"))));

        // czas trwania dłuższy niż godziny otwarcia
        mvc.perform(post(API).contentType(MediaType.APPLICATION_JSON).content("""
                        {"name": "Za długa", "durationMinutes": 600, "price": 10, "salesFrom": "2027-01-01",
                         "offering": {"opensAt": "10:00", "closesAt": "19:00"}}
                        """))
                .andExpect(status().isConflict());
    }

    @Test
    void suitabilityShowsWhatFitsTheGroup() throws Exception {
        mvc.perform(post(API + "/suitability").contentType(MediaType.APPLICATION_JSON).content("""
                        {"group": {"participants": [{"age": 9, "heightCm": 125}, {"age": 40, "heightCm": 180}]},
                         "visitDate": "2026-12-04"}
                        """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.name == 'Wawel z przewodnikiem')].suitable").value(hasItem(true)))
                .andExpect(jsonPath("$[?(@.name == 'Kolacja w Komnacie Solnej')].suitable").value(hasItem(false)))
                .andExpect(jsonPath("$[?(@.name == 'Park linowy')].suitable").value(hasItem(false)));
    }

    @Test
    void unknownAttractionReturns404() throws Exception {
        mvc.perform(get(API + "/00000000-0000-0000-0000-000000000000"))
                .andExpect(status().isNotFound());
    }

    @Test
    void invalidDataReturns400() throws Exception {
        mvc.perform(post(API).contentType(MediaType.APPLICATION_JSON).content("""
                        {"name": " ", "durationMinutes": 60, "price": 50, "salesFrom": "2027-03-01"}
                        """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(containsString("Nazwa")));
    }

    @Test
    void missingVersionOrGroupInPurchaseReturns400() throws Exception {
        String id = createCruise();
        buy(id, "{\"features\": {\"język\": \"PL\"}, \"group\": " + TWO_ADULTS + "}")
                .andExpect(status().isBadRequest());
        buy(id, "{\"versionSeen\": 1, \"features\": {\"język\": \"PL\"}}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(containsString("group")));
    }

    @Test
    void sampleDataIsLoaded() throws Exception {
        mvc.perform(get(API))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].status").value(hasItem("DRAFT")))
                .andExpect(jsonPath("$[*].status").value(hasItem("ACTIVE")));
    }
}
