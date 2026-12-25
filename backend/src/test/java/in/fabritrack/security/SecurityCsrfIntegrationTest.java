package in.fabritrack.security;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(properties = {
    "ADMIN_PASSWORD=test-admin-password",
    "spring.security.oauth2.client.registration.google.client-id=test-client-id",
    "spring.security.oauth2.client.registration.google.client-secret=test-client-secret",
    "spring.datasource.url=jdbc:h2:mem:csrf-integration;DB_CLOSE_DELAY=-1",
    "spring.jpa.hibernate.ddl-auto=create-drop"
})
@AutoConfigureMockMvc
class SecurityCsrfIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void adminApiRequiresAdministratorAuthentication() throws Exception {
        mockMvc.perform(get("/api/dashboard"))
            .andExpect(status().is3xxRedirection());
    }

    @Test
    void customerProfileRequiresCustomerSession() throws Exception {
        mockMvc.perform(get("/api/customer/me"))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void publicEnquiryPostRejectsRequestWithoutCsrfToken() throws Exception {
        mockMvc.perform(post("/api/enquiries")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}"))
            .andExpect(status().isForbidden());
    }

    @Test
    void validCsrfTokenPassesSecurityFilterAndEnquiryValidationRuns() throws Exception {
        mockMvc.perform(post("/api/enquiries")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}"))
            .andExpect(status().isBadRequest());
    }

    @Test
    void customerLogoutRejectsRequestWithoutCsrfToken() throws Exception {
        mockMvc.perform(post("/api/customer/logout"))
            .andExpect(status().isForbidden());
    }

    @Test
    void customerLogoutRequiresCsrfAndInvalidatesSession() throws Exception {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("FABRITRACK_CUSTOMER_ID", 999L);

        mockMvc.perform(post("/api/customer/logout")
                .session(session)
                .with(csrf()))
            .andExpect(status().isNoContent());

        assertTrue(session.isInvalid(), "Logout should invalidate the HTTP session");
    }
}
