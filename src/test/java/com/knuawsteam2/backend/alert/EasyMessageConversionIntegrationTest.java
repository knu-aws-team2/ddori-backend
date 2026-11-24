package com.knuawsteam2.backend.alert;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.knuawsteam2.backend.TestcontainersConfiguration;
import com.knuawsteam2.backend.global.security.JwtIssuer;
import com.knuawsteam2.backend.global.security.Role;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class EasyMessageConversionIntegrationTest {

    private static final String URL = "/api/mock/disaster-messages";

    @Autowired
    MockMvc mockMvc;

    @Autowired
    DisasterAlertRepository repository;

    @Autowired
    JwtIssuer jwtIssuer;

    @MockitoBean
    EasyMessageConverter converter;

    @AfterEach
    void cleanUp() {
        repository.deleteAll();
    }

    private String body(String serialNumber) {
        return """
                {
                  "serialNumber": "%s",
                  "message": "[행정안전부] 대구 북구 지진 발생. 낙하물로부터 몸 보호에 유의 바랍니다.",
                  "regionName": "대구광역시 북구",
                  "emergencyStep": "긴급재난",
                  "disasterType": "지진"
                }
                """.formatted(serialNumber);
    }

    private void send(String serialNumber, int expectedStatus) throws Exception {
        mockMvc.perform(post(URL)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtIssuer.issueAccessToken(1L, Role.GUARDIAN))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(serialNumber)))
                .andExpect(status().is(expectedStatus));
    }

    private DisasterAlert find(String serialNumber) {
        return repository.findBySerialNumber(serialNumber).orElseThrow();
    }

    private void givenConversionSucceeds() {
        given(converter.convert(any())).willReturn(
                new EasyMessage("땅이 흔들려요.", List.of(new Term("낙하물", "위에서 떨어지는 물건"))));
        given(converter.name()).willReturn("fake");
    }

    @Test
    void 새_알림을_만들면_커밋_후_쉬운_말_변환이_끝난다() throws Exception {
        givenConversionSucceeds();
        String serial = "MOCK-it-" + UUID.randomUUID();

        send(serial, 201);

        await().atMost(Duration.ofSeconds(5)).untilAsserted(() -> {
            DisasterAlert alert = find(serial);
            assertThat(alert.getConversionStatus()).isEqualTo(ConversionStatus.DONE);
            assertThat(alert.getEasyMessage()).isEqualTo("땅이 흔들려요.");
            assertThat(alert.getConvertedBy()).isEqualTo("fake");
        });
    }

    @Test
    void 변환이_실패하면_알림은_FAILED_로_남는다() throws Exception {
        given(converter.convert(any())).willThrow(new EasyMessageConversionException("실패"));
        String serial = "MOCK-it-" + UUID.randomUUID();

        send(serial, 201);

        await().atMost(Duration.ofSeconds(5)).untilAsserted(() ->
                assertThat(find(serial).getConversionStatus()).isEqualTo(ConversionStatus.FAILED));
    }

    @Test
    void 같은_일련번호를_두_번_보내도_변환은_한_번만_한다() throws Exception {
        givenConversionSucceeds();

        send("MOCK-it-1", 201);
        send("MOCK-it-1", 200);

        await().atMost(Duration.ofSeconds(5)).untilAsserted(() ->
                assertThat(find("MOCK-it-1").getConversionStatus()).isEqualTo(ConversionStatus.DONE));
        verify(converter, times(1)).convert(any());
    }
}
