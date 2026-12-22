package in.fabritrack;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Map;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class ApiControllerIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;

    @Test
    void createAndListCustomerEnquiry() throws Exception {
        mockMvc.perform(post("/api/enquiries")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "customerName", "Test Customer",
                                "phone", "9876543210",
                                "workType", "Gate Fabrication",
                                "quantity", 2))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").exists())
                .andExpect(jsonPath("$.status").value("NEW"));

        mockMvc.perform(get("/api/enquiries"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].customerName").value("Test Customer"));
    }

    @Test
    void rejectEnquiryWhenRequiredFieldsAreMissing() throws Exception {
        mockMvc.perform(post("/api/enquiries")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"customerName\":\"\",\"phone\":\"9876543210\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void createWorkerAndProject() throws Exception {
        String workerResponse = mockMvc.perform(post("/api/workers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "fullName", "Test Welder",
                                "phone", "9876501234",
                                "trade", "Welding",
                                "experienceYears", 5))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.availability").value("AVAILABLE"))
                .andReturn().getResponse().getContentAsString();

        long workerId = objectMapper.readTree(workerResponse).get("id").asLong();

        mockMvc.perform(post("/api/projects")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "projectName", "Test Shed",
                                "customerName", "Test Customer",
                                "assignedWorkerId", workerId))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PLANNING"));
    }

    @Test
    void rejectProjectForUnknownWorker() throws Exception {
        mockMvc.perform(post("/api/projects")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"projectName\":\"Test Shed\",\"customerName\":\"Test Customer\",\"assignedWorkerId\":999999}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void calculateQuotationTotal() throws Exception {
        mockMvc.perform(post("/api/quotations")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"customerName\":\"Test Customer\",\"workDescription\":\"Steel gate\",\"quantity\":3,\"unitRate\":\"1250.00\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.totalAmount").value(3750.00))
                .andExpect(jsonPath("$.status").value("DRAFT"));
    }

    @Test
    void dashboardReturnsAllSummaryCounters() throws Exception {
        mockMvc.perform(get("/api/dashboard"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.enquiries").exists())
                .andExpect(jsonPath("$.workers").exists())
                .andExpect(jsonPath("$.projects").exists())
                .andExpect(jsonPath("$.quotations").exists());
    }
}
