package pl.wycieczki.product.api;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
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

    @Autowired
    WebApplicationContext context;

    MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).build();
    }

    String createCruise() throws Exception {
        String body = mvc.perform(post(API).contentType(MediaType.APPLICATION_JSON).content("""
                        {"name": "Rejs po rzece", "durationMinutes": 60, "price": 50,
                         "features": {"język": ["PL", "EN"]}, "salesFrom": "2027-03-01"}
                        """))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.status").value("DRAFT"))
                .andExpect(jsonPath("$.current.number").value(1))
                .andExpect(jsonPath("$.current.price").value(50.0))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        return JsonPath.read(body, "$.id");
    }

    String purchase(int versionSeen, String language) {
        return """
                {"versionSeen": %d, "features": {"język": "%s"}, "date": "2027-03-01"}
                """.formatted(versionSeen, language);
    }

    @Test
    void fullScenario() throws Exception {
        String id = createCruise();
        String url = API + "/" + id;

        // 1. Szkicu nie można kupić
        mvc.perform(post(url + "/purchases").contentType(MediaType.APPLICATION_JSON).content(purchase(1, "PL")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value(containsString("DRAFT")));

        // 2. Publikacja i zakup wersji 1 ("paragon Anny")
        mvc.perform(post(url + "/publish"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"));
        mvc.perform(post(url + "/purchases").contentType(MediaType.APPLICATION_JSON).content(purchase(1, "PL")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.version").value(1))
                .andExpect(jsonPath("$.price").value(50.0));

        // 3. Zmiana ceny tworzy wersję 2
        mvc.perform(put(url + "/price").contentType(MediaType.APPLICATION_JSON).content("{\"price\": 65}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.versionCount").value(2))
                .andExpect(jsonPath("$.current.price").value(65.0));

        // 4. Koszyk ze starą wersją jest odrzucany z informacją o zmianie
        mvc.perform(post(url + "/purchases").contentType(MediaType.APPLICATION_JSON).content(purchase(1, "PL")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value(containsString("50.00 -> 65.00")));

        // 5. Niedozwolony język
        mvc.perform(post(url + "/purchases").contentType(MediaType.APPLICATION_JSON).content(purchase(2, "DE")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value(containsString("DE")));

        // 6. Stara wersja nadal istnieje
        mvc.perform(get(url + "/versions"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].price").value(50.0));

        // 7. Filtr "do kupienia w danym dniu"
        mvc.perform(get(API).param("sellableOn", "2027-03-01"))
                .andExpect(jsonPath("$[*].current.name").value(hasItem("Rejs po rzece")));
        mvc.perform(get(API).param("sellableOn", "2027-02-28"))
                .andExpect(jsonPath("$[*].current.name").value(not(hasItem("Rejs po rzece"))));

        // 8. Wycofanej nie można kupić, ale nadal jest w katalogu
        mvc.perform(post(url + "/withdraw")).andExpect(status().isOk());
        mvc.perform(post(url + "/purchases").contentType(MediaType.APPLICATION_JSON).content(purchase(2, "PL")))
                .andExpect(status().isConflict());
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
    void missingVersionInPurchaseReturns400() throws Exception {
        String id = createCruise();
        mvc.perform(post(API + "/" + id + "/purchases").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"features\": {\"język\": \"PL\"}}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void sampleDataIsLoaded() throws Exception {
        mvc.perform(get(API))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].status").value(hasItem("DRAFT")))
                .andExpect(jsonPath("$[*].status").value(hasItem("ACTIVE")));
    }
}
