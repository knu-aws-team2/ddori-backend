package com.knuawsteam2.backend.guardian;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.knuawsteam2.backend.TestcontainersConfiguration;
import com.knuawsteam2.backend.global.security.JwtIssuer;
import com.knuawsteam2.backend.global.security.Role;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest(properties = "guardian.events.timeout=2s")
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class GuardianEventControllerTest {

    static final String EVENTS = "/api/guardians/me/events";

    @Autowired
    MockMvc mockMvc;

    @Autowired
    JwtIssuer jwtIssuer;

    @Autowired
    GuardianEventEmitters emitters;

    @AfterEach
    void tearDown() {
        emitters.completeAll();
    }

    String bearer(long id, Role role) {
        return "Bearer " + jwtIssuer.issueAccessToken(id, role);
    }

    @Test
    void 보호자_토큰이면_스트림이_열리고_connected를_받는다() throws Exception {
        mockMvc.perform(get(EVENTS)
                        .accept(MediaType.TEXT_EVENT_STREAM)
                        .header(HttpHeaders.AUTHORIZATION, bearer(9001, Role.GUARDIAN)))
                .andExpect(request().asyncStarted())
                .andExpect(header().string(HttpHeaders.CONTENT_TYPE, startsWith("text/event-stream")))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content()
                        .string(containsString("event:connected")));
    }

    @Test
    void 연결이_끝난_뒤_asyncDispatch도_200이다() throws Exception {
        MvcResult result = mockMvc.perform(get(EVENTS)
                        .accept(MediaType.TEXT_EVENT_STREAM)
                        .header(HttpHeaders.AUTHORIZATION, bearer(9002, Role.GUARDIAN)))
                .andExpect(request().asyncStarted())
                .andReturn();

        emitters.completeAll();

        mockMvc.perform(asyncDispatch(result)).andExpect(status().isOk());
    }

    @Test
    void 아이_토큰은_403_FORBIDDEN() throws Exception {
        mockMvc.perform(get(EVENTS)
                        .accept(MediaType.TEXT_EVENT_STREAM)
                        .header(HttpHeaders.AUTHORIZATION, bearer(9003, Role.CHILD)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    void 토큰이_없으면_401() throws Exception {
        mockMvc.perform(get(EVENTS).accept(MediaType.TEXT_EVENT_STREAM))
                .andExpect(status().isUnauthorized());
    }
}
