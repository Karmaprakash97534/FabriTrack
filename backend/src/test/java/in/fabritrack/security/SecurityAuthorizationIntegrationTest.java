package in.fabritrack.security;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;\nimport org.springframework.security.authentication.UsernamePasswordAuthenticationToken;\nimport org.springframework.security.core.authority.SimpleGrantedAuthority;\nimport org.springframework.security.core.context.SecurityContext;\nimport org.springframework.security.core.context.SecurityContextImpl;\nimport java.util.List;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;\nimport static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Exercises the real Spring Security filter chain using the isolated in-memory
 * H2 database configured by application.properties. No production credentials
 * or customer records are used.
 */
@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.MOCK,
    properties = {
        "ADMIN_USERNAME=qa-admin",
        "ADMIN_PASSWORD=qa-only-test-password",
        "spring.datasource.url=jdbc:h2:mem:fabritrack-security-test;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.security.oauth2.client.registration.google.client-id=test-client-id",
        "spring.security.oauth2.client.registration.google.client-secret=test-client-secret"
    }
)
@AutoConfigureMockMvc
class SecurityAuthorizationIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void anonymousVisitorIsRedirectedFromAdminApiToLoginPage() throws Exception {
        mockMvc.perform(get("/api/customers"))
            .andExpect(status().is3xxRedirection())
            .andExpect(redirectedUrl("http://localhost/login.html"));
    }

    @Test
    void anonymousVisitorCannotReadCustomerProfile() throws Exception {
        mockMvc.perform(get("/api/customer/me"))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void anonymousVisitorCannotReadCustomerProjects() throws Exception {
        mockMvc.perform(get("/api/customer/projects"))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void anonymousVisitorCannotReadCustomerQuotations() throws Exception {
        mockMvc.perform(get("/api/customer/quotations"))
            .andExpect(status().isUnauthorized());
    }
}
