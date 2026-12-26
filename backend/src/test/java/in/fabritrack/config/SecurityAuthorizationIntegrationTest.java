package in.fabritrack.config;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import in.fabritrack.repo.ErpUserRepository;
import in.fabritrack.model.ErpUser;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import static org.junit.jupiter.api.Assertions.assertThrows;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
    "ADMIN_PASSWORD=test-admin-password",
    "spring.security.oauth2.client.registration.google.client-id=test-client",
    "spring.security.oauth2.client.registration.google.client-secret=test-secret"
})
@AutoConfigureMockMvc
class SecurityAuthorizationIntegrationTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ErpUserRepository users;

    @Autowired
    private UserDetailsService userDetailsService;

    @Test
    @WithMockUser(username = "accountant", roles = "ACCOUNTANT")
    void authenticatedErpUserCanReadOwnRoleContext() throws Exception {
        mvc.perform(get("/api/erp/session"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.username").value("accountant"))
            .andExpect(jsonPath("$.roles[0]").value("ROLE_ACCOUNTANT"));
    }

    @Test
    void unauthenticatedUserCannotReadErpMaterials() throws Exception {
        mvc.perform(get("/api/erp/materials"))
            .andExpect(status().is3xxRedirection());
    }

    @Test
    @WithMockUser(username = "storekeeper", roles = "STOREKEEPER")
    void storekeeperCannotCreateCustomerInvoice() throws Exception {
        mvc.perform(post("/api/erp/dispatches/1/invoices")
                .with(csrf()).contentType(MediaType.APPLICATION_JSON).content("{}"))
            .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "accountant", roles = "ACCOUNTANT")
    void accountantCanReachInvoiceCreationEndpoint() throws Exception {
        mvc.perform(post("/api/erp/dispatches/1/invoices")
                .with(csrf()).contentType(MediaType.APPLICATION_JSON).content("{}"))
            .andExpect(status().isNotFound());
    }

    @Test
    @WithMockUser(username = "production-manager", roles = "PRODUCTION_MANAGER")
    void productionManagerCanReachDispatchCreationEndpoint() throws Exception {
        mvc.perform(post("/api/erp/production-orders/1/dispatches")
                .with(csrf()).contentType(MediaType.APPLICATION_JSON).content("{}"))
            .andExpect(status().isNotFound());
    }

    @Test
    @WithMockUser(username = "accountant", roles = "ACCOUNTANT")
    void accountantCannotCreateDispatch() throws Exception {
        mvc.perform(post("/api/erp/production-orders/1/dispatches")
                .with(csrf()).contentType(MediaType.APPLICATION_JSON).content("{}"))
            .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "storekeeper", roles = "STOREKEEPER")
    void storekeeperCannotRecordSupplierPayment() throws Exception {
        mvc.perform(post("/api/erp/purchase-orders/1/payments")
                .with(csrf()).contentType(MediaType.APPLICATION_JSON).content("{}"))
            .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "production-manager", roles = "PRODUCTION_MANAGER")
    void productionManagerCannotReadPurchaseOrders() throws Exception {
        mvc.perform(get("/api/erp/purchase-orders"))
            .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "storekeeper", roles = "STOREKEEPER")
    void storekeeperCannotReadBillOfMaterials() throws Exception {
        mvc.perform(get("/api/erp/bom"))
            .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "accountant", roles = "ACCOUNTANT")
    void accountantCanReadDispatchRecords() throws Exception {
        mvc.perform(get("/api/erp/dispatches"))
            .andExpect(status().isOk());
    }

    @Test
    @WithMockUser(username = "accountant", roles = "ACCOUNTANT")
    void accountantCannotReadInventoryMaterials() throws Exception {
        mvc.perform(get("/api/erp/materials"))
            .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "storekeeper", roles = "STOREKEEPER")
    void storekeeperCanReadInventoryMaterials() throws Exception {
        mvc.perform(get("/api/erp/materials"))
            .andExpect(status().isOk());
    }

    @Test
    @WithMockUser(username = "accountant", roles = "ACCOUNTANT")
    void accountantCannotReadProductionOrders() throws Exception {
        mvc.perform(get("/api/erp/production-orders"))
            .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "production-manager", roles = "PRODUCTION_MANAGER")
    void productionManagerCanReadProductionOrders() throws Exception {
        mvc.perform(get("/api/erp/production-orders"))
            .andExpect(status().isOk());
    }

    @Test
    @WithMockUser(username = "admin", roles = "ADMIN")
    void adminCanReviewAuditTrailForWriteRequests() throws Exception {
        mvc.perform(post("/api/erp/materials")
                .with(csrf()).contentType(MediaType.APPLICATION_JSON).content("{}"))
            .andExpect(status().isBadRequest());

        mvc.perform(get("/api/erp/audit-logs"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].actorUsername").value("admin"))
            .andExpect(jsonPath("$[0].httpMethod").value("POST"))
            .andExpect(jsonPath("$[0].requestPath").value("/api/erp/materials"))
            .andExpect(jsonPath("$[0].responseStatus").value(400));
    }
    @Test
    @WithMockUser(username = "admin", roles = "ADMIN")
    void adminCanCreateAndListDatabaseBackedErpUsersWithoutExposingPassword() throws Exception {
        mvc.perform(post("/api/erp/users")
                .with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"qa-operator\",\"password\":\"strong-test-password\",\"role\":\"STOREKEEPER\"}"))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.username").value("qa-operator"))
            .andExpect(jsonPath("$.role").value("STOREKEEPER"))
            .andExpect(jsonPath("$.passwordHash").doesNotExist());

        mvc.perform(get("/api/erp/users"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[?(@.username == 'qa-operator')]").exists());
    }

    @Test
    @WithMockUser(username = "storekeeper", roles = "STOREKEEPER")
    void nonAdminCannotManageErpUsers() throws Exception {
        mvc.perform(get("/api/erp/users"))
            .andExpect(status().isForbidden());
    }


    @Test
    @WithMockUser(username = "admin", roles = "ADMIN")
    void duplicateErpUsernameIsRejected() throws Exception {
        String payload = "{\"username\":\"duplicate-user-check\",\"password\":\"strong-test-password\",\"role\":\"STOREKEEPER\"}";
        mvc.perform(post("/api/erp/users").with(csrf()).contentType(MediaType.APPLICATION_JSON).content(payload)).andExpect(status().isCreated());
        mvc.perform(post("/api/erp/users").with(csrf()).contentType(MediaType.APPLICATION_JSON).content(payload)).andExpect(status().isConflict());
    }

    @Test
    @WithMockUser(username = "admin", roles = "ADMIN")
    void shortPasswordIsRejectedWhenCreatingErpUser() throws Exception {
        mvc.perform(post("/api/erp/users").with(csrf()).contentType(MediaType.APPLICATION_JSON)
            .content("{\"username\":\"short-password-check\",\"password\":\"short\",\"role\":\"STOREKEEPER\"}"))
            .andExpect(status().isBadRequest());
    }

    @Test
    @WithMockUser(username = "admin", roles = "ADMIN")
    void unsupportedErpRoleIsRejected() throws Exception {
        mvc.perform(post("/api/erp/users").with(csrf()).contentType(MediaType.APPLICATION_JSON)
            .content("{\"username\":\"invalid-role-check\",\"password\":\"strong-test-password\",\"role\":\"SUPERUSER\"}"))
            .andExpect(status().isBadRequest());
    }

    @Test
    @WithMockUser(username = "qa-maintainer", roles = "ADMIN")
    void lastActiveAdministratorCannotBeDisabledOrDemotedByAnotherAdmin() throws Exception {
        ErpUser activeAdmin = users.findAllByOrderByUsernameAsc().stream()
            .filter(user -> user.enabled && "ADMIN".equals(user.role)).findFirst().orElseThrow();
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put("/api/erp/users/" + activeAdmin.id)
            .with(csrf()).contentType(MediaType.APPLICATION_JSON)
            .content("{\"role\":\"STOREKEEPER\",\"enabled\":false}"))
            .andExpect(status().isConflict());
    }

    @Test
    @WithMockUser(username = "admin", roles = "ADMIN")
    void administratorCanUpdateAnotherErpUsersRole() throws Exception {
        ErpUser target = users.findByUsernameIgnoreCase("qa-update-check").orElseGet(() -> {
            ErpUser created = new ErpUser();
            created.username = "qa-update-check";
            created.passwordHash = new org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder().encode("strong-test-password");
            created.role = "STOREKEEPER"; created.enabled = true;
            return users.save(created);
        });
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put("/api/erp/users/" + target.id)
            .with(csrf()).contentType(MediaType.APPLICATION_JSON)
            .content("{\"role\":\"ACCOUNTANT\",\"enabled\":true}"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.role").value("ACCOUNTANT")).andExpect(jsonPath("$.enabled").value(true));
    }

    @Test
    void disabledDatabaseUserCannotBeLoadedForAuthentication() {
        ErpUser disabled = new ErpUser();
        disabled.username = "disabled-login-check";
        disabled.passwordHash = new org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder().encode("strong-test-password");
        disabled.role = "STOREKEEPER"; disabled.enabled = false;
        users.save(disabled);
        try { assertThrows(UsernameNotFoundException.class, () -> userDetailsService.loadUserByUsername(disabled.username)); }
        finally { users.delete(disabled); }
    }


    @Test
    @WithMockUser(username = "production-manager", roles = "PRODUCTION_MANAGER")
    void productionManagerCanReachAiProductionPlannerEndpoint() throws Exception {
        mvc.perform(post("/api/erp/ai/production-plan")
                .with(csrf()).contentType(MediaType.APPLICATION_JSON).content("{}"))
            .andExpect(status().isBadRequest());
    }

    @Test
    @WithMockUser(username = "admin", roles = "ADMIN")
    void adminCanReachAiProductionPlannerEndpoint() throws Exception {
        mvc.perform(post("/api/erp/ai/production-plan")
                .with(csrf()).contentType(MediaType.APPLICATION_JSON).content("{}"))
            .andExpect(status().isBadRequest());
    }

    @Test
    @WithMockUser(username = "accountant", roles = "ACCOUNTANT")
    void accountantCannotRunAiProductionPlanner() throws Exception {
        mvc.perform(post("/api/erp/ai/production-plan")
                .with(csrf()).contentType(MediaType.APPLICATION_JSON).content("{}"))
            .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "storekeeper", roles = "STOREKEEPER")
    void storekeeperCannotRunAiProductionPlanner() throws Exception {
        mvc.perform(post("/api/erp/ai/production-plan")
                .with(csrf()).contentType(MediaType.APPLICATION_JSON).content("{}"))
            .andExpect(status().isForbidden());
    }

}
