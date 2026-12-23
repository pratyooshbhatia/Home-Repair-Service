package edu.sst.homerepairservicehub;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import edu.sst.homerepairservicehub.repository.CustomerProfileRepository;
import edu.sst.homerepairservicehub.repository.RepairRequestRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:test",
        "spring.datasource.username=sa",
        "spring.datasource.password="})
@AutoConfigureMockMvc
class ApiIntegrationTests {

    private static final String SAM = """
            {"name": "Sam Patel", "email": "sam@example.test",
             "description": "Customer in North District", "tags": ["north-district"]}""";

    private static final String LEE = """
            {"name": "Lee Moreno", "email": "Lee@Example.test", "description": "Customer in Harbour Ward"}""";

    private static final long UNKNOWN_ID = 999_999;

    @Autowired
    private MockMvc mvc;
    @Autowired
    private CustomerProfileRepository profiles;
    @Autowired
    private RepairRequestRepository repairRequests;

    private long samId;

    @BeforeEach
    void createSam() throws Exception {
        repairRequests.deleteAll();
        profiles.deleteAll();
        samId = createdId(post("/api/profiles"), SAM);
    }

    // Customer profiles

    @Test
    void createsListsAndRetrievesProfiles() throws Exception {
        send(post("/api/profiles"), LEE.replace("{\"name\"", "{\"id\": 77, \"name\""))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value("lee@example.test"))
                .andExpect(jsonPath("$.tags", empty()));

        mvc.perform(get("/api/profiles")).andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(2)));
        mvc.perform(get("/api/profiles/{id}", samId)).andExpect(status().isOk())
                .andExpect(content().json("""
                        {"id": %d, "name": "Sam Patel", "email": "sam@example.test",
                         "description": "Customer in North District", "tags": ["north-district"]}"""
                        .formatted(samId), JsonCompareMode.STRICT));
    }

    @Test
    void replacesEveryProfileFieldAndKeepsTheId() throws Exception {
        send(put("/api/profiles/{id}", samId), """
                {"id": 77, "name": "Sam P", "email": "SAM@example.test",
                 "description": "Customer in South District", "tags": []}""")
                .andExpect(status().isOk());

        mvc.perform(get("/api/profiles/{id}", samId))
                .andExpect(content().json("""
                        {"id": %d, "name": "Sam P", "email": "sam@example.test",
                         "description": "Customer in South District", "tags": []}"""
                        .formatted(samId), JsonCompareMode.STRICT));
    }

    @Test
    void patchingOneProfileFieldPreservesTheRest() throws Exception {
        send(patch("/api/profiles/{id}", samId),
                "{\"description\": \"Customer in East District\", \"name\": null, \"email\": null, \"tags\": null}")
                .andExpect(status().isOk());

        mvc.perform(get("/api/profiles/{id}", samId))
                .andExpect(jsonPath("$.description").value("Customer in East District"))
                .andExpect(jsonPath("$.name").value("Sam Patel"))
                .andExpect(jsonPath("$.email").value("sam@example.test"))
                .andExpect(jsonPath("$.tags", contains("north-district")));
    }

    @Test
    void patchReplacesOrClearsSuppliedTags() throws Exception {
        send(patch("/api/profiles/{id}", samId), "{\"tags\": [\" Riverside \", \"riverside\", \"old-town\"]}")
                .andExpect(jsonPath("$.tags", contains("Riverside", "old-town")));
        send(patch("/api/profiles/{id}", samId), "{\"tags\": []}").andExpect(status().isOk());
        mvc.perform(get("/api/profiles/{id}", samId)).andExpect(jsonPath("$.tags", empty()));
    }

    @Test
    void searchesProfilesByCompleteTagIgnoringCase() throws Exception {
        send(patch("/api/profiles/{id}", samId), "{\"tags\": [\"north-district\", \"riverside\"]}");

        mvc.perform(get("/api/profiles/search").param("tag", "North-DISTRICT")).andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(samId))
                .andExpect(jsonPath("$[0].tags", contains("north-district", "riverside")));
        for (String tag : new String[] {"north", "%", "unknown"}) {
            mvc.perform(get("/api/profiles/search").param("tag", tag)).andExpect(status().isOk())
                    .andExpect(jsonPath("$", empty()));
        }
    }

    @Test
    void rejectsAnEmailUsedByAnotherProfile() throws Exception {
        long leeId = createdId(post("/api/profiles"), LEE);

        send(post("/api/profiles"), SAM.replace("sam@", "SAM@")).andExpect(status().isConflict());
        send(put("/api/profiles/{id}", leeId), SAM).andExpect(status().isConflict());
        send(patch("/api/profiles/{id}", leeId), "{\"email\": \"Sam@Example.test\"}")
                .andExpect(status().isConflict());
        mvc.perform(get("/api/profiles/{id}", leeId))
                .andExpect(jsonPath("$.name").value("Lee Moreno"))
                .andExpect(jsonPath("$.email").value("lee@example.test"));
    }

    @Test
    void letsAProfileKeepItsOwnEmailInAnyCase() throws Exception {
        send(put("/api/profiles/{id}", samId), SAM.replace("sam@", "SAM@")).andExpect(status().isOk());
        send(patch("/api/profiles/{id}", samId), "{\"email\": \"Sam@Example.test\"}").andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("sam@example.test"));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{\"email\": \"a@example.test\", \"description\": \"d\", \"tags\": []}",
            "{\"name\": \" \", \"email\": \"a@example.test\", \"description\": \"d\", \"tags\": []}",
            "{\"name\": \"A\", \"description\": \"d\", \"tags\": []}",
            "{\"name\": \"A\", \"email\": \"not-an-email\", \"description\": \"d\", \"tags\": []}",
            "{\"name\": \"A\", \"email\": \"a@example.test\", \"tags\": []}",
            "{\"name\": \"A\", \"email\": \"a@example.test\", \"description\": \"d\", \"tags\": [\" \"]}",
            "{\"name\": \"A\", \"email\": \"a@example.test\", \"description\": \"d\", \"tags\": [null]}",
            "{not json"})
    void rejectsInvalidProfiles(String body) throws Exception {
        send(post("/api/profiles"), body).andExpect(status().isBadRequest());
        send(put("/api/profiles/{id}", samId), body).andExpect(status().isBadRequest());
    }

    @ParameterizedTest
    @ValueSource(strings = {"{\"name\": \"\"}", "{\"name\": \"  \"}", "{\"email\": \"\"}", "{\"email\": \" \"}",
            "{\"email\": \"nope\"}", "{\"description\": \" \"}", "{\"tags\": [\"\"]}",
            "{\"tags\": \"north-district\"}"})
    void rejectsInvalidProfilePatches(String body) throws Exception {
        send(patch("/api/profiles/{id}", samId), body).andExpect(status().isBadRequest());
    }

    @Test
    void enforcesTheDocumentedLengthLimits() throws Exception {
        send(patch("/api/profiles/{id}", samId), "{\"description\": \"" + "x".repeat(2000) + "\"}")
                .andExpect(status().isOk());
        send(patch("/api/profiles/{id}", samId), "{\"description\": \"" + "x".repeat(2001) + "\"}")
                .andExpect(status().isBadRequest());
        send(patch("/api/profiles/{id}", samId), "{\"tags\": [\"" + "x".repeat(51) + "\"]}")
                .andExpect(status().isBadRequest());
    }

    @Test
    void putRequiresTagsButCreateDoesNot() throws Exception {
        send(put("/api/profiles/{id}", samId), LEE).andExpect(status().isBadRequest());
        send(post("/api/profiles"), LEE).andExpect(status().isCreated());
    }

    @Test
    void returns404ForAMissingProfile() throws Exception {
        mvc.perform(get("/api/profiles/{id}", UNKNOWN_ID)).andExpect(status().isNotFound());
        send(put("/api/profiles/{id}", UNKNOWN_ID), SAM).andExpect(status().isNotFound());
        send(patch("/api/profiles/{id}", UNKNOWN_ID), "{}").andExpect(status().isNotFound());
    }

    // Repair requests

    @Test
    void createsListsAndRetrievesRepairRequests() throws Exception {
        long id = createLeakingTap();

        mvc.perform(get("/api/listings")).andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(1)));
        mvc.perform(get("/api/listings/{id}", id)).andExpect(status().isOk())
                .andExpect(content().json("""
                        {"id": %d, "title": "Leaking kitchen tap", "description": "Kitchen tap leaks at the base",
                         "tags": ["plumbing"], "ownerId": %d}"""
                        .formatted(id, samId), JsonCompareMode.STRICT));
    }

    @Test
    void replacesEveryRepairRequestFieldAndKeepsTheId() throws Exception {
        long id = createLeakingTap();
        long leeId = createdId(post("/api/profiles"), LEE);

        send(put("/api/listings/{id}", id), """
                {"id": 77, "title": "Flickering light", "description": "Hall light flickers",
                 "tags": ["electrical"], "ownerId": %d}""".formatted(leeId)).andExpect(status().isOk());

        mvc.perform(get("/api/listings/{id}", id))
                .andExpect(content().json("""
                        {"id": %d, "title": "Flickering light", "description": "Hall light flickers",
                         "tags": ["electrical"], "ownerId": %d}"""
                        .formatted(id, leeId), JsonCompareMode.STRICT));
    }

    @Test
    void patchingOneRepairRequestFieldPreservesTheRest() throws Exception {
        long id = createLeakingTap();
        send(patch("/api/listings/{id}", id),
                "{\"title\": \"Dripping kitchen tap\", \"description\": null, \"tags\": null, \"ownerId\": null}")
                .andExpect(status().isOk());

        mvc.perform(get("/api/listings/{id}", id))
                .andExpect(jsonPath("$.title").value("Dripping kitchen tap"))
                .andExpect(jsonPath("$.description").value("Kitchen tap leaks at the base"))
                .andExpect(jsonPath("$.tags", contains("plumbing")))
                .andExpect(jsonPath("$.ownerId").value(samId));
    }

    @Test
    void searchesRepairRequestsByCompleteTagIgnoringCase() throws Exception {
        long first = createLeakingTap();
        long second = createdId(post("/api/listings"), listing("Blocked drain", samId, "\"urgent\", \"Plumbing\""));

        mvc.perform(get("/api/listings/search").param("tag", "PLUMBing")).andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", containsInAnyOrder((int) first, (int) second)));
        mvc.perform(get("/api/listings/search").param("tag", "plumb")).andExpect(status().isOk())
                .andExpect(jsonPath("$", empty()));
    }

    @Test
    void findsRepairRequestsThroughTheirOwner() throws Exception {
        long leeId = createdId(post("/api/profiles"), LEE);
        createLeakingTap();
        createdId(post("/api/listings"), listing("Blocked drain", samId, ""));

        mvc.perform(get("/api/listings/by-owner/{id}", samId)).andExpect(status().isOk())
                .andExpect(jsonPath("$[*].title", containsInAnyOrder("Leaking kitchen tap", "Blocked drain")));
        mvc.perform(get("/api/listings/by-owner/{id}", leeId)).andExpect(status().isOk())
                .andExpect(jsonPath("$", empty()));
        mvc.perform(get("/api/listings/by-owner/{id}", UNKNOWN_ID)).andExpect(status().isNotFound());
    }

    @Test
    void returns404ForAMissingRepairRequestOrOwner() throws Exception {
        long id = createLeakingTap();

        mvc.perform(get("/api/listings/{id}", UNKNOWN_ID)).andExpect(status().isNotFound());
        send(put("/api/listings/{id}", UNKNOWN_ID), listing("X", samId, "")).andExpect(status().isNotFound());
        send(patch("/api/listings/{id}", UNKNOWN_ID), "{}").andExpect(status().isNotFound());

        send(post("/api/listings"), listing("X", UNKNOWN_ID, "")).andExpect(status().isNotFound());
        send(put("/api/listings/{id}", id), listing("X", UNKNOWN_ID, "")).andExpect(status().isNotFound());
        send(patch("/api/listings/{id}", id), "{\"title\": \"X\", \"ownerId\": " + UNKNOWN_ID + "}")
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/listings/{id}", id))
                .andExpect(jsonPath("$.title").value("Leaking kitchen tap"))
                .andExpect(jsonPath("$.ownerId").value(samId));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{\"title\": \"X\", \"description\": \"Y\", \"tags\": []}",
            "{\"title\": \"\", \"description\": \"Y\", \"tags\": [], \"ownerId\": 1}",
            "{\"title\": \"X\", \"tags\": [], \"ownerId\": 1}",
            "{\"title\": \"X\", \"description\": \"Y\", \"tags\": [], \"ownerId\": \"abc\"}"})
    void rejectsInvalidRepairRequests(String body) throws Exception {
        long id = createLeakingTap();
        send(post("/api/listings"), body).andExpect(status().isBadRequest());
        send(put("/api/listings/{id}", id), body).andExpect(status().isBadRequest());
    }

    @ParameterizedTest
    @ValueSource(strings = {"{\"title\": \" \"}", "{\"description\": \"\"}", "{\"tags\": [null]}"})
    void rejectsInvalidRepairRequestPatches(String body) throws Exception {
        send(patch("/api/listings/{id}", createLeakingTap()), body).andExpect(status().isBadRequest());
    }

    @ParameterizedTest
    @ValueSource(strings = {"/api/profiles", "/api/listings"})
    void rejectsBadIdsAndSearches(String route) throws Exception {
        mvc.perform(get(route + "/abc")).andExpect(status().isBadRequest());
        mvc.perform(get(route + "/search")).andExpect(status().isBadRequest());
        mvc.perform(get(route + "/search").param("tag", " ")).andExpect(status().isBadRequest());
    }

    private long createLeakingTap() throws Exception {
        return createdId(post("/api/listings"), listing("Leaking kitchen tap", samId, "\"plumbing\""));
    }

    private static String listing(String title, long ownerId, String tags) {
        return """
                {"title": "%s", "description": "Kitchen tap leaks at the base",
                 "tags": [%s], "ownerId": %d}""".formatted(title, tags, ownerId);
    }

    private long createdId(MockHttpServletRequestBuilder request, String body) throws Exception {
        String json = send(request, body).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.<Number>read(json, "$.id").longValue();
    }

    private ResultActions send(MockHttpServletRequestBuilder request, String body) throws Exception {
        return mvc.perform(request.contentType(MediaType.APPLICATION_JSON).content(body));
    }
}
