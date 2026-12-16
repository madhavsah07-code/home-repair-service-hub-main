package edu.sst.homerepairservicehub;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import edu.sst.homerepairservicehub.entity.CustomerProfile;
import edu.sst.homerepairservicehub.entity.RepairRequest;
import edu.sst.homerepairservicehub.repository.CustomerProfileRepository;
import edu.sst.homerepairservicehub.repository.RepairRequestRepository;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest
@AutoConfigureMockMvc
class HomeRepairApiIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private CustomerProfileRepository customerProfileRepository;

    @Autowired
    private RepairRequestRepository repairRequestRepository;

    @BeforeEach
    void cleanDatabase() {
        repairRequestRepository.deleteAll();
        customerProfileRepository.deleteAll();
    }

    @Test
    void emptyListsAndNoMatchSearchesReturnEmptyArrays() throws Exception {
        mockMvc.perform(get("/api/profiles"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        mockMvc.perform(get("/api/listings"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        mockMvc.perform(get("/api/profiles/search").param("tag", "north-district"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        mockMvc.perform(get("/api/listings/search").param("tag", "plumbing"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void walkthroughSampleCreateSearchAndOwnerLookupWorkEndToEnd() throws Exception {
        long samId = createProfile(
                "Sam Patel",
                "sam@example.test",
                "Customer in North District",
                "[\"north-district\", \"weekend\"]"
        );

        long tapId = createListing(
                "Leaking kitchen tap",
                "Kitchen tap leaks at the base",
                "[\"plumbing\", \"kitchen\"]",
                samId
        );

        // Mixed-case exact tag searches
        mockMvc.perform(get("/api/profiles/search").param("tag", "NORTH-DISTRICT"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id", is((int) samId)))
                .andExpect(jsonPath("$[0].name", is("Sam Patel")))
                .andExpect(jsonPath("$[0].email", is("sam@example.test")))
                .andExpect(jsonPath("$[0].tags", containsInAnyOrder("north-district", "weekend")));

        // GET by ID and GET list return DTO shapes only
        mockMvc.perform(get("/api/profiles/{id}", samId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id", is((int) samId)))
                .andExpect(jsonPath("$.name", is("Sam Patel")));

        mockMvc.perform(get("/api/profiles"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id", is((int) samId)));

        mockMvc.perform(get("/api/listings/{id}", tapId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id", is((int) tapId)))
                .andExpect(jsonPath("$.customerId", is((int) samId)))
                .andExpect(jsonPath("$.owner").doesNotExist());

        mockMvc.perform(get("/api/listings"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].customerId", is((int) samId)));

        // Partial tag must NOT match
        mockMvc.perform(get("/api/profiles/search").param("tag", "north"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        mockMvc.perform(get("/api/listings/search").param("tag", "PlUmBiNg"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id", is((int) tapId)))
                .andExpect(jsonPath("$[0].title", is("Leaking kitchen tap")))
                .andExpect(jsonPath("$[0].customerId", is((int) samId)));

        mockMvc.perform(get("/api/listings/by-owner/{ownerId}", samId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id", is((int) tapId)))
                .andExpect(jsonPath("$[0].customerId", is((int) samId)));
    }

    @Test
    void putAndPatchRulesForCustomerProfiles() throws Exception {
        long samId = createProfile(
                "Sam Patel",
                "sam@example.test",
                "Customer in North District",
                "[\"north-district\"]"
        );
        long mayaId = createProfile(
                "Maya Nair",
                "maya@example.test",
                "Customer in South District",
                "[\"south-district\"]"
        );

        // PUT updates full editable state while keeping same email and ID
        mockMvc.perform(put("/api/profiles/{id}", samId)
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Samir Patel",
                                  "email": "sam@example.test",
                                  "description": "Updated North District address notes",
                                  "tags": ["north-district", "urgent"]
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id", is((int) samId)))
                .andExpect(jsonPath("$.name", is("Samir Patel")))
                .andExpect(jsonPath("$.description", is("Updated North District address notes")))
                .andExpect(jsonPath("$.tags", containsInAnyOrder("north-district", "urgent")));

        // PATCH updates only supplied field and treats explicit null as no-op
        mockMvc.perform(patch("/api/profiles/{id}", samId)
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "name": null,
                                  "description": "Evening availability in North District"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id", is((int) samId)))
                .andExpect(jsonPath("$.name", is("Samir Patel")))
                .andExpect(jsonPath("$.email", is("sam@example.test")))
                .andExpect(jsonPath("$.description", is("Evening availability in North District")))
                .andExpect(jsonPath("$.tags", containsInAnyOrder("north-district", "urgent")));

        // Conflict when PATCH/PUT uses another profile's email (case-insensitive)
        mockMvc.perform(patch("/api/profiles/{id}", samId)
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "MAYA@EXAMPLE.TEST"
                                }
                                """))
                .andExpect(status().isConflict());

        mockMvc.perform(put("/api/profiles/{id}", mayaId)
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Maya Nair",
                                  "email": "SAM@example.test",
                                  "description": "South District",
                                  "tags": ["south-district"]
                                }
                                """))
                .andExpect(status().isConflict());
    }

    @Test
    void putAndPatchRulesForRepairRequestsAndOwnerChecks() throws Exception {
        long samId = createProfile(
                "Sam Patel",
                "sam@example.test",
                "Customer in North District",
                "[\"north-district\"]"
        );
        long emptyOwnerId = createProfile(
                "Ananya Verma",
                "ananya@example.test",
                "Customer in East District",
                "[\"east-district\"]"
        );

        long listingId = createListing(
                "Leaking kitchen tap",
                "Kitchen tap leaks at the base",
                "[\"plumbing\"]",
                samId
        );

        // PUT replaces full editable state and preserves id + customerId
        mockMvc.perform(put("/api/listings/{id}", listingId)
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Replacing kitchen mixer tap",
                                  "description": "Base seal is worn and drips continuously",
                                  "tags": ["plumbing", "fixture"]
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id", is((int) listingId)))
                .andExpect(jsonPath("$.customerId", is((int) samId)))
                .andExpect(jsonPath("$.title", is("Replacing kitchen mixer tap")))
                .andExpect(jsonPath("$.tags", containsInAnyOrder("plumbing", "fixture")));

        // PATCH updates only title and ignores explicit null on description
        mockMvc.perform(patch("/api/listings/{id}", listingId)
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Urgent kitchen mixer tap replacement",
                                  "description": null
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id", is((int) listingId)))
                .andExpect(jsonPath("$.customerId", is((int) samId)))
                .andExpect(jsonPath("$.title", is("Urgent kitchen mixer tap replacement")))
                .andExpect(jsonPath("$.description", is("Base seal is worn and drips continuously")))
                .andExpect(jsonPath("$.tags", containsInAnyOrder("plumbing", "fixture")));

        // Existing owner with zero listings returns 200 and empty list
        mockMvc.perform(get("/api/listings/by-owner/{ownerId}", emptyOwnerId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        // Unknown owner returns 404
        mockMvc.perform(get("/api/listings/by-owner/{ownerId}", 999999))
                .andExpect(status().isNotFound());
    }

    @Test
    void validationConflictsAndNotFoundErrorsReturnExpectedStatuses() throws Exception {
        createProfile(
                "Sam Patel",
                "sam@example.test",
                "Customer in North District",
                "[\"north-district\"]"
        );

        // 409 duplicate email (case-insensitive)
        mockMvc.perform(post("/api/profiles")
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Sam Two",
                                  "email": "SAM@EXAMPLE.TEST",
                                  "description": "Another profile",
                                  "tags": ["north-district"]
                                }
                                """))
                .andExpect(status().isConflict());

        // 400 invalid profile inputs
        mockMvc.perform(post("/api/profiles")
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "   ",
                                  "email": "not-an-email",
                                  "description": "Valid description",
                                  "tags": []
                                }
                                """))
                .andExpect(status().isBadRequest());

        // 400 blank tag search & missing tag query param
        mockMvc.perform(get("/api/profiles/search").param("tag", "   "))
                .andExpect(status().isBadRequest());

        mockMvc.perform(get("/api/listings/search"))
                .andExpect(status().isBadRequest());

        // 404 missing owner when creating listing
        mockMvc.perform(post("/api/listings")
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Broken hinge",
                                  "description": "Cabinet door hinge snapped",
                                  "tags": ["carpentry"],
                                  "customerId": 999999
                                }
                                """))
                .andExpect(status().isNotFound());

        // 404 missing records
        mockMvc.perform(get("/api/profiles/999999")).andExpect(status().isNotFound());
        mockMvc.perform(get("/api/listings/999999")).andExpect(status().isNotFound());
        mockMvc.perform(patch("/api/profiles/999999")
                        .contentType(APPLICATION_JSON)
                        .content("{\"name\": \"Ghost\"}"))
                .andExpect(status().isNotFound());
        mockMvc.perform(patch("/api/listings/999999")
                        .contentType(APPLICATION_JSON)
                        .content("{\"title\": \"Ghost\"}"))
                .andExpect(status().isNotFound());

        // 400 invalid PATCH inputs (blank non-null string or empty tags array)
        long samId = customerProfileRepository.findByEmailIgnoreCase("sam@example.test").orElseThrow().getId();
        mockMvc.perform(patch("/api/profiles/{id}", samId)
                        .contentType(APPLICATION_JSON)
                        .content("{\"name\": \"   \"}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(patch("/api/profiles/{id}", samId)
                        .contentType(APPLICATION_JSON)
                        .content("{\"tags\": []}"))
                .andExpect(status().isBadRequest());

        // 400 null/blank tag element, non-positive customerId, malformed JSON, non-numeric IDs
        mockMvc.perform(post("/api/profiles")
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Maya Nair",
                                  "email": "maya@example.test",
                                  "description": "South District",
                                  "tags": ["south-district", null]
                                }
                                """))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/listings")
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Broken hinge",
                                  "description": "Cabinet door hinge snapped",
                                  "tags": ["carpentry"],
                                  "customerId": 0
                                }
                                """))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/profiles")
                        .contentType(APPLICATION_JSON)
                        .content("{invalid-json"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(get("/api/profiles/abc")).andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/listings/abc")).andExpect(status().isBadRequest());

        // 404 PUT on missing records & 400 PUT/PATCH invalid listing inputs
        mockMvc.perform(put("/api/profiles/999999")
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Ghost",
                                  "email": "ghost@example.test",
                                  "description": "Missing",
                                  "tags": ["north-district"]
                                }
                                """))
                .andExpect(status().isNotFound());

        mockMvc.perform(put("/api/listings/999999")
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Ghost",
                                  "description": "Missing",
                                  "tags": ["plumbing"]
                                }
                                """))
                .andExpect(status().isNotFound());

        long listingId = createListing(
                "Tap leak",
                "Slow drip under sink",
                "[\"plumbing\"]",
                samId
        );
        mockMvc.perform(patch("/api/listings/{id}", listingId)
                        .contentType(APPLICATION_JSON)
                        .content("{\"title\": \"  \"}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(patch("/api/listings/{id}", listingId)
                        .contentType(APPLICATION_JSON)
                        .content("{\"tags\": [\"\"]}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void requiredRepositoryMethodsWorkDirectly() {
        CustomerProfile savedProfile = customerProfileRepository.save(new CustomerProfile(
                "Sam Patel",
                "sam@example.test",
                "Customer in North District",
                Set.of("north-district", "North")
        ));
        repairRequestRepository.save(new RepairRequest(
                "Leaking kitchen tap",
                "Kitchen tap leaks at the base",
                Set.of("plumbing", "kitchen"),
                savedProfile
        ));

        assertThat(customerProfileRepository.findByEmailIgnoreCase("SAM@EXAMPLE.TEST")).isPresent();
        var matchedProfiles = customerProfileRepository.findDistinctByTag("NORTH-DISTRICT");
        assertThat(matchedProfiles).hasSize(1);
        assertThat(matchedProfiles.getFirst().getTags()).containsExactlyInAnyOrder("north-district", "North");

        var matchedListings = repairRequestRepository.findDistinctByTag("PLUMBING");
        assertThat(matchedListings).hasSize(1);
        assertThat(matchedListings.getFirst().getTags()).containsExactlyInAnyOrder("plumbing", "kitchen");

        var ownerListings = repairRequestRepository.findByOwner_Id(savedProfile.getId());
        assertThat(ownerListings).hasSize(1);
        assertThat(ownerListings.getFirst().getOwner().getId()).isEqualTo(savedProfile.getId());
    }

    private long createProfile(String name, String email, String description, String tagsJsonArray) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/profiles")
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "%s",
                                  "email": "%s",
                                  "description": "%s",
                                  "tags": %s
                                }
                                """.formatted(name, email, description, tagsJsonArray)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andReturn();

        JsonNode body = objectMapper.readTree(result.getResponse().getContentAsString());
        return body.get("id").asLong();
    }

    private long createListing(String title, String description, String tagsJsonArray, long customerId)
            throws Exception {
        MvcResult result = mockMvc.perform(post("/api/listings")
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "%s",
                                  "description": "%s",
                                  "tags": %s,
                                  "customerId": %d
                                }
                                """.formatted(title, description, tagsJsonArray, customerId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andReturn();

        JsonNode body = objectMapper.readTree(result.getResponse().getContentAsString());
        return body.get("id").asLong();
    }
}
