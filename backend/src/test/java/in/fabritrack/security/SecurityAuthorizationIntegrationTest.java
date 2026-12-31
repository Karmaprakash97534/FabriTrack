package in.fabritrack.security;

import java.util.List;
import java.util.UUID;

import in.fabritrack.model.Customer;
import in.fabritrack.model.Project;
import in.fabritrack.model.Quotation;
import in.fabritrack.repo.CustomerRepository;
import in.fabritrack.repo.ProjectRepository;
import in.fabritrack.repo.QuotationRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextImpl;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Real filter-chain and customer ownership checks with synthetic H2 fixtures. */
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

    @Autowired private MockMvc mockMvc;
    @Autowired private CustomerRepository customers;
    @Autowired private QuotationRepository quotations;
    @Autowired private ProjectRepository projects;

    private Customer customerA;
    private Quotation customerBQuotation;
    private Project customerBProject;

    @BeforeEach
    void createSyntheticCustomerFixtures() {
        String unique = UUID.randomUUID().toString();
        customerA = new Customer();
        customerA.fullName = "QA Customer A";
        customerA.email = "qa-a-" + unique + "@example.test";
        customerA.phone = "9000000001";
        customerA.passwordHash = "not-used-in-session-test";
        customerA = customers.save(customerA);

        Customer customerB = new Customer();
        customerB.fullName = "QA Customer B";
        customerB.email = "qa-b-" + unique + "@example.test";
        customerB.phone = "9000000002";
        customerB.passwordHash = "not-used-in-session-test";
        customerB = customers.save(customerB);

        customerBQuotation = new Quotation();
        customerBQuotation.customerId = customerB.id;
        customerBQuotation.customerName = customerB.fullName;
        customerBQuotation.workDescription = "Synthetic QA quotation";
        customerBQuotation.status = "SENT";
        customerBQuotation = quotations.save(customerBQuotation);

        customerBProject = new Project();
        customerBProject.customerId = customerB.id;
        customerBProject.projectName = "Synthetic QA project";
        customerBProject.customerName = customerB.fullName;
        customerBProject.workType = "QA fixture";
        customerBProject.status = "PLANNING";
        customerBProject = projects.save(customerBProject);
    }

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

    @Test
    void customerCannotDecideAnotherCustomersQuotation() throws Exception {
        mockMvc.perform(post("/api/customer/quotations/" + customerBQuotation.id + "/decision")
                .sessionAttr("FABRITRACK_CUSTOMER_ID", customerA.id)
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"decision\":\"APPROVED\"}"))
            .andExpect(status().isNotFound());
    }

    @Test
    void customerCannotDownloadAnotherCustomersQuotationPdf() throws Exception {
        mockMvc.perform(get("/api/customer/quotations/" + customerBQuotation.id + "/pdf")
                .sessionAttr("FABRITRACK_CUSTOMER_ID", customerA.id))
            .andExpect(status().isNotFound());
    }

    @Test
    void customerCannotReadAnotherCustomersProjectUpdates() throws Exception {
        mockMvc.perform(get("/api/customer/projects/" + customerBProject.id + "/updates")
                .sessionAttr("FABRITRACK_CUSTOMER_ID", customerA.id))
            .andExpect(status().isNotFound());
    }
}
