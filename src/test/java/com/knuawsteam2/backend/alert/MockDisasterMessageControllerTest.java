package com.knuawsteam2.backend.alert;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.knuawsteam2.backend.TestcontainersConfiguration;
import com.knuawsteam2.backend.global.security.JwtIssuer;
import com.knuawsteam2.backend.global.security.Role;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@Transactional
class MockDisasterMessageControllerTest {

    private static final String URL = "/api/mock/disaster-messages";

    @Autowired
    MockMvc mockMvc;

    @Autowired
    DisasterAlertRepository disasterAlertRepository;

    @Autowired
    JwtIssuer jwtIssuer;

    private String bearer(Role role) {
        return "Bearer " + jwtIssuer.issueAccessToken(1L, role);
    }

    /** 모의 재난문자 API는 관리자 토큰이 있어야 부를 수 있다. 컨트롤러는 토큰의 관리자 id를 쓰지 않는다. */
    private MockHttpServletRequestBuilder adminPost() {
        return post(URL).header(HttpHeaders.AUTHORIZATION, bearer(Role.ADMIN));
    }

    private MockHttpServletRequestBuilder adminGet() {
        return get(URL).header(HttpHeaders.AUTHORIZATION, bearer(Role.ADMIN));
    }

    @Test
    void 모의_재난문자를_보내면_재난_알림이_만들어진다() throws Exception {
        mockMvc.perform(adminPost()
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "message": "[행정안전부] 대구 북구 지진 발생. 낙하물로부터 몸 보호에 유의 바랍니다.",
                                  "regionName": "대구광역시 북구",
                                  "emergencyStep": "긴급재난",
                                  "disasterType": "지진"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.alertId").isNumber())
                .andExpect(jsonPath("$.serialNumber").isNotEmpty())
                .andExpect(jsonPath("$.created").value(true));

        assertThat(disasterAlertRepository.count()).isEqualTo(1);
    }

    @Test
    void 일련번호를_지정하지_않으면_보낼_때마다_새_알림이_만들어진다() throws Exception {
        String body = """
                {
                  "message": "[행정안전부] 화재 발생. 인근 주민은 대피 바랍니다.",
                  "regionName": "대구광역시 북구",
                  "emergencyStep": "긴급재난",
                  "disasterType": "화재"
                }
                """;

        mockMvc.perform(adminPost().contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated());
        mockMvc.perform(adminPost().contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated());

        assertThat(disasterAlertRepository.count()).isEqualTo(2);
    }

    @Test
    void 같은_일련번호로_다시_보내면_알림을_만들지_않는다() throws Exception {
        String body = """
                {
                  "serialNumber": "MOCK-dup-test",
                  "message": "[행정안전부] 호우경보 발효. 하천변 접근을 자제하세요.",
                  "regionName": "대구광역시 북구",
                  "emergencyStep": "안전안내",
                  "disasterType": "호우"
                }
                """;

        mockMvc.perform(adminPost().contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated());
        mockMvc.perform(adminPost().contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.serialNumber").value("MOCK-dup-test"))
                .andExpect(jsonPath("$.created").value(false));

        assertThat(disasterAlertRepository.count()).isEqualTo(1);
    }

    @Test
    void 일련번호가_MOCK으로_시작하지_않으면_400을_돌려준다() throws Exception {
        // 실제 재난문자 번호(숫자)를 모의 문자가 먼저 차지하면 나중에 들어온 실제 문자가 중복으로 버려진다.
        for (String serialNumber : new String[] {"218001", "", "MOCK-demo 1"}) {
            mockMvc.perform(adminPost()
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "serialNumber": "%s",
                                      "message": "[행정안전부] 지진 발생.",
                                      "regionName": "대구광역시 북구",
                                      "emergencyStep": "긴급재난",
                                      "disasterType": "지진"
                                    }
                                    """.formatted(serialNumber)))
                    .andExpect(status().isBadRequest());
        }

        assertThat(disasterAlertRepository.count()).isZero();
    }

    @Test
    void 긴급단계가_정해진_값이_아니면_400을_돌려준다() throws Exception {
        mockMvc.perform(adminPost()
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "message": "[행정안전부] 지진 발생.",
                                  "regionName": "대구광역시 북구",
                                  "emergencyStep": "긴급",
                                  "disasterType": "지진"
                                }
                                """))
                .andExpect(status().isBadRequest());

        assertThat(disasterAlertRepository.count()).isZero();
    }

    @Test
    void 문자_내용이_비어_있으면_400을_돌려준다() throws Exception {
        mockMvc.perform(adminPost()
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "message": " ",
                                  "regionName": "대구광역시 북구",
                                  "emergencyStep": "긴급재난",
                                  "disasterType": "지진"
                                }
                                """))
                .andExpect(status().isBadRequest());

        assertThat(disasterAlertRepository.count()).isZero();
    }

    private static final String VALID_BODY = """
            {
              "message": "[행정안전부] 대구 북구 지진 발생. 낙하물로부터 몸 보호에 유의 바랍니다.",
              "regionName": "대구광역시 북구",
              "emergencyStep": "긴급재난",
              "disasterType": "지진"
            }
            """;

    @Test
    void 토큰_없이_보내면_401이고_알림을_만들지_않는다() throws Exception {
        mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));

        assertThat(disasterAlertRepository.count()).isZero();
    }

    @Test
    void 아이_토큰으로_보내면_403이고_알림을_만들지_않는다() throws Exception {
        mockMvc.perform(post(URL)
                        .header(HttpHeaders.AUTHORIZATION, bearer(Role.CHILD))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_BODY))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));

        assertThat(disasterAlertRepository.count()).isZero();
    }

    @Test
    void 관리자는_모의_재난문자를_보낼_수_있다() throws Exception {
        mockMvc.perform(adminPost().contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                .andExpect(status().isCreated());

        assertThat(disasterAlertRepository.count()).isEqualTo(1);
    }

    @Test
    void 보호자_토큰으로_보내면_403이고_알림을_만들지_않는다() throws Exception {
        mockMvc.perform(post(URL)
                        .header(HttpHeaders.AUTHORIZATION, bearer(Role.GUARDIAN))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_BODY))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));

        assertThat(disasterAlertRepository.count()).isZero();
    }

    @Test
    void 최근_모의_재난문자_목록을_최신순으로_조회하고_실제_문자는_제외한다() throws Exception {
        Instant base = Instant.parse("2026-11-26T10:00:00Z");

        DisasterAlert realAlert = new DisasterAlert(new DisasterMessage(
                "218001", "[행정안전부] 실제 재난문자", "대구광역시 북구", "긴급재난", "지진", base.plusSeconds(30)));
        DisasterAlert olderMock = new DisasterAlert(new DisasterMessage(
                "MOCK-old-1", "[시연] 호우경보 발효", "대구광역시 북구", "안전안내", "호우", base));
        olderMock.completeConversion(
                new EasyMessage("비가 아주 많이 와요.", List.of(new Term("호우경보", "비가 많이 올 때 알리는 거예요."))),
                "test-ai");
        DisasterAlert newerMock = new DisasterAlert(new DisasterMessage(
                "MOCK-new-2", "[시연] 지진 발생", "대구광역시 북구", "긴급재난", "지진", base.plusSeconds(10)));

        disasterAlertRepository.saveAll(List.of(realAlert, olderMock, newerMock));

        mockMvc.perform(adminGet())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].serialNumber").value("MOCK-new-2"))
                .andExpect(jsonPath("$[0].conversionStatus").value("PENDING"))
                .andExpect(jsonPath("$[0].easyMessage").value(FallbackSentences.of("지진")))
                .andExpect(jsonPath("$[0].terms").isEmpty())
                .andExpect(jsonPath("$[1].serialNumber").value("MOCK-old-1"))
                .andExpect(jsonPath("$[1].conversionStatus").value("DONE"))
                .andExpect(jsonPath("$[1].easyMessage").value("비가 아주 많이 와요."))
                .andExpect(jsonPath("$[1].terms[0].word").value("호우경보"));
    }

    @Test
    void 목록_조회는_관리자_토큰이_아니면_거부한다() throws Exception {
        mockMvc.perform(get(URL))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));

        mockMvc.perform(get(URL).header(HttpHeaders.AUTHORIZATION, bearer(Role.GUARDIAN)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));

        mockMvc.perform(get(URL).header(HttpHeaders.AUTHORIZATION, bearer(Role.CHILD)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }
}
