package com.flownex.shared.api;

import com.flownex.shared.infrastructure.SystemStatusService;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.mockito.Mockito.mock;

class SystemControllerTest {

    private final MockMvc mockMvc = MockMvcBuilders
            .standaloneSetup(new SystemController(mock(SystemStatusService.class)))
            .build();

    @Test
    void returnsServiceStatus() throws Exception {
        mockMvc.perform(get("/api/v1/system/ping"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.service").value("flownex-api"));
    }
}
