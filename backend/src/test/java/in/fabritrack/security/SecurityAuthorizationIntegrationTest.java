package in.fabritrack.security;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextImpl;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Exercises the real Spring Security filter chain using an isolated in-memory
 * H2 database. No production credentials or customer records are used.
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

    @Test
    void authenticatedAdminCanReadAdminApi() throws Exception {
        SecurityContext context = new SecurityContextImpl(
            new UsernamePasswordAuthenticationToken(
                "qa-admin", "not-used", List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))));
        mockMvc.perform(get("/api/customers")
                .sessionAttr("SPRING_SECURITY_CONTEXT", context))
            .andExpect(status().isOk());
    }

    @Test
    void stateChangingCustomerRequestRequiresCsrfToken() throws Exception {
        mockMvc.perform(post("/api/customer/logout"))
            .andExpect(status().isForbidden());
    }
}
