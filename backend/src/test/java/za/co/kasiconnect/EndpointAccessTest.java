package za.co.kasiconnect;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
class EndpointAccessTest {

    @Autowired
    MockMvc mvc;

    @Test
    void healthIsUp() throws Exception {
        mvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.components").doesNotExist());
    }

    @Test
    void otherActuatorEndpointsAreClosed() throws Exception {
        mvc.perform(get("/actuator/env")).andExpect(status().isUnauthorized());
    }

    @Test
    void apiDocsAreAvailableOutsideProduction() throws Exception {
        mvc.perform(get("/v3/api-docs")).andExpect(status().isOk());
    }

    @Test
    void locationSearchIsPublicAndValidatesItsBodyBeforeCallingTheProvider() throws Exception {
        mvc.perform(post("/api/v1/geocoding/search")
                        .contentType("application/json")
                        .content("""
                                {"query":"ab"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
    }

    @Test
    void notificationInboxRequiresAuthentication() throws Exception {
        mvc.perform(get("/api/v1/my/notifications"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void favouritesRequireAuthentication() throws Exception {
        mvc.perform(get("/api/v1/my/favourites"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void enquiriesRequireAuthentication() throws Exception {
        mvc.perform(get("/api/v1/my/enquiries"))
                .andExpect(status().isUnauthorized());
    }
}
