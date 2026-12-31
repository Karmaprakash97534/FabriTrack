package in.fabritrack.controller;

import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.forwardedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class DemoPageControllerTest {
    @Test
    void demoRouteForwardsToSpaEntryPoint() throws Exception {
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new DemoPageController()).build();

        mockMvc.perform(get("/demo"))
                .andExpect(status().isOk())
                .andExpect(forwardedUrl("/index.html"));
    }

    @Test
    void catalogueRouteForwardsToSpaEntryPoint() throws Exception {
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new DemoPageController()).build();

        mockMvc.perform(get("/catalogue"))
                .andExpect(status().isOk())
                .andExpect(forwardedUrl("/index.html"));
    }
}
