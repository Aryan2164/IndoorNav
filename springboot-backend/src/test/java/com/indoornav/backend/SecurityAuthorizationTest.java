package com.indoornav.backend;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.http.HttpMethod;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestTemplate;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withResourceNotFound;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {"ml.service.internal-token=export-test-token", "ml.service.url=http://127.0.0.1:8000"})
@AutoConfigureMockMvc
@ActiveProfiles("h2")
class SecurityAuthorizationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private RestTemplate mlClient;

    @Test
    void modelExportRequiresAuthentication() throws Exception {
        mockMvc.perform(get("/api/ml/export").param("buildingId", "1").param("floorId", "1"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @WithMockUser(roles = "USER")
    void modelExportUsesServerScopeAndInternalToken() throws Exception {
        String exportUrl = "http://127.0.0.1:8000/model/export?building_id=1&floor_id=1&mode=demo";
        var originalFactory = mlClient.getRequestFactory();
        var upstream = MockRestServiceServer.bindTo(mlClient).build();
        try {
            mockMvc.perform(get("/api/ml/export").param("buildingId", "1").param("floorId", "0"))
                    .andExpect(status().isUnprocessableEntity());
            mockMvc.perform(get("/api/ml/export").param("buildingId", "2").param("floorId", "1"))
                    .andExpect(status().isUnprocessableEntity());
            mockMvc.perform(get("/api/ml/export").param("buildingId", "1").param("floorId", "1").param("demo", "false"))
                    .andExpect(status().isUnprocessableEntity());

            upstream.expect(requestTo(exportUrl)).andExpect(method(HttpMethod.GET))
                    .andExpect(org.springframework.test.web.client.match.MockRestRequestMatchers.header(
                            "X-Internal-Token", "export-test-token"))
                    .andRespond(withSuccess("{\"schema_version\":1,\"model_version\":\"active\"}", MediaType.APPLICATION_JSON));
            upstream.expect(requestTo(exportUrl)).andRespond(withResourceNotFound());
            mockMvc.perform(get("/api/ml/export").param("buildingId", "1").param("floorId", "1"))
                    .andExpect(status().isOk()).andExpect(header().string("Cache-Control", "no-store"))
                    .andExpect(jsonPath("$.model_version").value("active"));
            mockMvc.perform(get("/api/ml/export").param("buildingId", "1").param("floorId", "1"))
                    .andExpect(status().isNotFound());
            upstream.verify();
        } finally {
            mlClient.setRequestFactory(originalFactory);
        }
    }

    @Test
    void corsAllowsConfiguredBrowserAndRejectsUnlistedOrigin() throws Exception {
        for (String origin : new String[] {"http://localhost:8080", "http://127.0.0.1:5500"}) {
            mockMvc.perform(options("/api/fingerprints")
                            .header("Origin", origin)
                            .header("Access-Control-Request-Method", "POST")
                            .header("Access-Control-Request-Headers", "Authorization, Content-Type"))
                    .andExpect(status().isOk())
                    .andExpect(header().string("Access-Control-Allow-Origin", origin));
        }
        mockMvc.perform(options("/api/fingerprints")
                        .header("Origin", "https://unlisted.example")
                        .header("Access-Control-Request-Method", "POST"))
                .andExpect(status().isForbidden())
                .andExpect(header().doesNotExist("Access-Control-Allow-Origin"));
    }

    @Test
    void publicBuildingsEndpointIsAccessible() throws Exception {
        mockMvc.perform(get("/api/buildings"))
                .andExpect(status().isOk());
    }

    @Test
    void unauthenticatedBuildingCreateReturns401() throws Exception {
        mockMvc.perform(post("/api/buildings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Test\",\"totalFloors\":1}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @WithMockUser(username = "user", roles = "USER")
    void userRoleCannotCreateBuildingOrExportFingerprints() throws Exception {
        mockMvc.perform(post("/api/buildings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Test\",\"totalFloors\":1}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/fingerprints/export"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "surveyor", roles = "SURVEYOR")
    void surveyorCanReadStatsButCannotTrainModel() throws Exception {
        mockMvc.perform(get("/api/fingerprints/stats").param("floorId", "1"))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/ml/train")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "admin", roles = "ADMIN")
    void adminCanAccessPendingFeedbackAndAuthMe() throws Exception {
        mockMvc.perform(get("/api/position/feedback/pending"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/auth/me"))
                .andExpect(status().isOk());
    }
}
