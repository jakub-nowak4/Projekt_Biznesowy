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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Relacje między atrakcjami (w tym asymetryczna "wymaga"), wycieczki i pakiety przez REST API. */
@SpringBootTest
class PackageAndRelationApiTest {

    static final String GROUP = """
            {"participants": [{"age": 30}, {"age": 32}]}""";

    @Autowired
    WebApplicationContext context;

    MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).build();
    }

    /** Aktywna atrakcja trwająca 1 h, dostępna zawsze. */
    String activeAttraction(String name, int price) throws Exception {
        String body = mvc.perform(post("/api/attractions").contentType(MediaType.APPLICATION_JSON).content("""
                        {"name": "%s", "durationMinutes": 60, "price": %d, "salesFrom": "2027-01-01"}
                        """.formatted(name, price)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        String id = JsonPath.read(body, "$.id");
        mvc.perform(post("/api/attractions/" + id + "/publish")).andExpect(status().isOk());
        return id;
    }

    ResultActions relation(String from, String to, String type) throws Exception {
        return mvc.perform(post("/api/relations").contentType(MediaType.APPLICATION_JSON).content("""
                {"from": "%s", "to": "%s", "type": "%s"}
                """.formatted(from, to, type)));
    }

    String item(String id, String start) {
        return """
                {"attractionId": "%s", "versionSeen": 1, "visitDate": "2027-05-07", "startTime": "%s"}
                """.formatted(id, start);
    }

    String order(String... items) {
        return """
                {"items": [%s], "group": %s, "purchaseDate": "2027-05-01"}
                """.formatted(String.join(",", items), GROUP);
    }

    ResultActions buyPackage(String packageId, String json) throws Exception {
        return mvc.perform(post("/api/packages/" + packageId + "/purchases")
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    @Test
    void asymmetricRequirementBetweenAttractions() throws Exception {
        String mine = activeAttraction("Kopalnia testowa", 100);
        String dinner = activeAttraction("Kolacja testowa", 200);

        relation(dinner, mine, "REQUIRES")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.symmetric").value(false))
                .andExpect(jsonPath("$.description").value("Kolacja testowa wymaga Kopalnia testowa"));

        // ta sama relacja widziana z obu stron ma różne opisy
        mvc.perform(get("/api/attractions/" + dinner + "/relations"))
                .andExpect(jsonPath("$[0].direction").value("OUTGOING"))
                .andExpect(jsonPath("$[0].description").value("wymaga: Kopalnia testowa"));
        mvc.perform(get("/api/attractions/" + mine + "/relations"))
                .andExpect(jsonPath("$[0].direction").value("INCOMING"))
                .andExpect(jsonPath("$[0].description").value("jest wymagana przez: Kolacja testowa"));

        // kolacji nie kupimy samej, kopalnię tak
        String single = """
                {"versionSeen": 1, "group": %s, "purchaseDate": "2027-05-01"}""".formatted(GROUP);
        mvc.perform(post("/api/attractions/" + dinner + "/purchases").contentType(MediaType.APPLICATION_JSON).content(single))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value(containsString("wymaga: Kopalnia testowa")));
        mvc.perform(post("/api/attractions/" + mine + "/purchases").contentType(MediaType.APPLICATION_JSON).content(single))
                .andExpect(status().isCreated());

        // razem jako wycieczka (bez pakietu, bez rabatu)
        mvc.perform(post("/api/trips/purchases").contentType(MediaType.APPLICATION_JSON)
                        .content(order(item(mine, "10:00"), item(dinner, "18:00"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.items", hasSize(2)))
                .andExpect(jsonPath("$.subtotal").value(600.0))
                .andExpect(jsonPath("$.total").value(600.0));

        // sprzeczność: kolacja wymaga kopalni, więc nie mogą się wykluczać
        relation(mine, dinner, "EXCLUDES")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value(containsString("Sprzeczne")));

        mvc.perform(delete("/api/relations").param("from", dinner).param("to", mine).param("type", "REQUIRES"))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/attractions/" + dinner + "/relations")).andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void packageWithComponentGroups() throws Exception {
        String mine = activeAttraction("Kopalnia pakietowa", 100);
        String fair = activeAttraction("Jarmark pakietowy", 50);
        String dinner = activeAttraction("Kolacja pakietowa", 200);
        relation(dinner, mine, "REQUIRES").andExpect(status().isCreated());

        String body = mvc.perform(post("/api/packages").contentType(MediaType.APPLICATION_JSON).content("""
                        {"name": "Dzień testowy", "discountPercent": 10, "groups": [
                          {"name": "Popołudnie", "options": ["%s", "%s"], "min": 1, "max": 1},
                          {"name": "Wieczór", "options": ["%s"], "min": 0, "max": 1}]}
                        """.formatted(mine, fair, dinner)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.groups", hasSize(2)))
                .andExpect(jsonPath("$.groups[0].options[1].name").value("Jarmark pakietowy"))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        String packageId = JsonPath.read(body, "$.id");

        // Jarmark + Kolacja: kolacja wymaga kopalni
        buyPackage(packageId, order(item(fair, "10:00"), item(dinner, "18:00")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.violations").value(hasItem(containsString("wymaga: Kopalnia pakietowa"))));

        // dwie atrakcje z grupy "Popołudnie" (max 1)
        buyPackage(packageId, order(item(mine, "10:00"), item(fair, "12:00")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value(containsString("Popołudnie")));

        // nakładają się w czasie
        buyPackage(packageId, order(item(mine, "18:00"), item(dinner, "18:30")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value(containsString("nachodzi")));

        // poprawnie: (100 + 200) × 2 osoby = 600, minus 10% = 540
        buyPackage(packageId, order(item(mine, "10:00"), item(dinner, "18:00")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.packageName").value("Dzień testowy"))
                .andExpect(jsonPath("$.subtotal").value(600.0))
                .andExpect(jsonPath("$.discountPercent").value(10.0))
                .andExpect(jsonPath("$.total").value(540.0));

        // pakiet, w którym opcja wymaga czegoś spoza pakietu, nie da się utworzyć
        mvc.perform(post("/api/packages").contentType(MediaType.APPLICATION_JSON).content("""
                        {"name": "Sama kolacja", "groups": [{"name": "Wieczór", "options": ["%s"]}]}
                        """.formatted(dinner)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value(containsString("nie ma w pakiecie")));
    }

    @Test
    void samplePackageAndRelationsAreLoaded() throws Exception {
        mvc.perform(get("/api/packages"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].name").value(hasItem("Kraków w jeden dzień")));
        mvc.perform(get("/api/relations"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].description")
                        .value(hasItem("Kolacja w Komnacie Solnej wymaga Kopalnia Soli Wieliczka")));
    }

    @Test
    void unknownPackageReturns404() throws Exception {
        mvc.perform(get("/api/packages/00000000-0000-0000-0000-000000000000"))
                .andExpect(status().isNotFound());
    }
}
