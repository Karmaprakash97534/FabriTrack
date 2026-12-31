package in.fabritrack.security;

import in.fabritrack.model.Customer;
import in.fabritrack.model.Quotation;
import in.fabritrack.repo.CustomerRepository;
import in.fabritrack.repo.QuotationRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
    "ADMIN_USERNAME=test-admin",
    "ADMIN_PASSWORD=test-only-password",
    "GOOGLE_CLIENT_ID=test-client-id",
    "GOOGLE_CLIENT_SECRET=test-client-secret",
    "SPRING_DATASOURCE_URL=jdbc:h2:mem:security-integration;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE",
    "DB_USERNAME=sa",
    "DB_PASSWORD="
})
@AutoConfigureMockMvc
class SecuritySessionIntegrationTest {

    private static final String SESSION_CUSTOMER_ID = "FABRITRACK_CUSTOMER_ID";

    @Autowired MockMvc mvc;
    @Autowired CustomerRepository customers;
    @Autowired QuotationRepository quotations;

    private Customer customerA;
    private Customer customerB;
    private Quotation quotationForB;

    @BeforeEach
    void setUp() {
        quotations.deleteAll();
        customers.deleteAll();

        customerA = customer("customer-a@example.test", "Customer A");
        customerB = customer("customer-b@example.test", "Customer B");
        customerA = customers.saveAndFlush(customerA);
        customerB = customers.saveAndFlush(customerB);

        quotationForB = new Quotation();
        quotationForB.customerId = customerB.id;
        quotationForB.customerName = customerB.fullName;
        quotationForB.workDescription = "Fabrication work";
        quotationForB.quantity = 1;
        quotationForB.unitRate = new BigDecimal("100.00");
        quotationForB.totalAmount = new BigDecimal("100.00");
        quotationForB.status = "SENT";
        quotationForB = quotations.saveAndFlush(quotationForB);
    }

    @Test
    void anonymousAdminApiRequestRedirectsToLogin() throws Exception {
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/api/dashboard"))
            .andExpect(status().is3xxRedirection())
            .andExpect(redirectedUrl("/login.html"));
    }

    @Test
    @WithMockUser(username = "test-admin", roles = "ADMIN")
    void authenticatedAdminCanAccessAdminApi() throws Exception {
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/api/dashboard"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.enquiries").exists());
    }

    @Test
    void anonymousCustomerCannotReadOwnAccount() throws Exception {
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/api/customer/me"))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void customerCannotDecideOnAnotherCustomersQuotation() throws Exception {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(SESSION_CUSTOMER_ID, customerA.id);

        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                .post("/api/customer/quotations/{id}/decision", quotationForB.id)
                .session(session)
                .with(csrf())
                .contentType("application/json")
                .content("{\"decision\":\"APPROVED\"}"))
            .andExpect(status().isNotFound());

        assertEquals("SENT", quotations.findById(quotationForB.id).orElseThrow().status,
            "A cross-customer request must not change the quotation state");
    }

    @Test
    void logoutInvalidatesCustomerSession() throws Exception {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(SESSION_CUSTOMER_ID, customerA.id);

        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                .post("/api/customer/logout").session(session).with(csrf()))
            .andExpect(status().isNoContent());

        assertTrue(session.isInvalid());
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/api/customer/me"))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void csrfIsRequiredEvenForPublicEnquirySubmission() throws Exception {
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                .post("/api/enquiries")
                .contentType("application/json")
                .content("{\"customerName\":\"Test\",\"phone\":\"9876543210\",\"workType\":\"Steel work\"}"))
            .andExpect(status().isForbidden());
    }

    private Customer customer(String email, String name) {
        Customer customer = new Customer();
        customer.email = email;
        customer.fullName = name;
        customer.phone = "9876543210";
        customer.passwordHash = "test-password-hash";
        return customer;
    }
}
