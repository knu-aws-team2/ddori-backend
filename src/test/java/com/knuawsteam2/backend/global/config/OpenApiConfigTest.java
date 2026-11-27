package com.knuawsteam2.backend.global.config;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.knuawsteam2.backend.TestcontainersConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class OpenApiConfigTest {

    @Autowired
    MockMvc mockMvc;

    @Test
    void API_문서의_서버_주소는_요청_Host와_상관없이_상대_경로다() throws Exception {
        mockMvc.perform(get("/v3/api-docs").header("Host", "ec2-1-2-3-4.ap-southeast-2.compute.amazonaws.com"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.servers.length()").value(1))
                .andExpect(jsonPath("$.servers[0].url").value("/"));
    }

    @Test
    void 아이와_보호자_대피소_API의_operationId를_구분한다() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/children/me/shelters'].get.operationId")
                        .value("getShelters"))
                .andExpect(jsonPath("$.paths['/api/guardians/me/children/{childId}/shelters'].get.operationId")
                        .value("getSheltersForGuardian"));
    }
}
