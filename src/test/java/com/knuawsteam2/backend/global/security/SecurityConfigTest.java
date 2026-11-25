package com.knuawsteam2.backend.global.security;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.knuawsteam2.backend.TestcontainersConfiguration;
import com.knuawsteam2.backend.account.Admin;
import com.knuawsteam2.backend.account.AdminRepository;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class SecurityConfigTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    JwtEncoder jwtEncoder;

    @Autowired
    JwtIssuer jwtIssuer;

    @Autowired
    AdminRepository adminRepository;

    @Test
    void 허용_목록에_없는_주소를_로그인_없이_부르면_401과_UNAUTHORIZED를_돌려준다() throws Exception {
        mockMvc.perform(get("/api/guardians/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"))
                .andExpect(jsonPath("$.instance").value("/api/guardians/me"));
    }

    @Test
    void 가입_주소도_POST가_아니면_로그인이_필요하다() throws Exception {
        mockMvc.perform(get("/api/auth/guardian/signup"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void API_문서는_로그인_없이_볼_수_있다() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk());
    }

    @Test
    void Swagger_UI_주소는_로그인_없이_열린다() throws Exception {
        mockMvc.perform(get("/swagger-ui.html"))
                .andExpect(status().is3xxRedirection());
    }

    @Test
    void 서버_상태는_로그인_없이_UP만_보여_준다() throws Exception {
        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.components").doesNotExist());
    }

    @Test
    void 상태_확인_외의_actuator_주소는_열지_않는다() throws Exception {
        mockMvc.perform(get("/actuator/env"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void 서명이_맞지_않는_토큰이면_401과_UNAUTHORIZED를_돌려준다() throws Exception {
        String forged = "eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiIxIiwicm9sZSI6IkdVQVJESUFOIn0.invalid-signature";

        mockMvc.perform(get("/api/guardians/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + forged))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void 만료된_토큰이면_401과_UNAUTHORIZED를_돌려준다() throws Exception {
        // 검증할 때 시계 오차를 60초까지 봐주므로 그보다 넉넉히 지난 시각으로 만든다.
        Instant past = Instant.now().minusSeconds(600);
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .subject("1")
                .claim(JwtIssuer.ROLE_CLAIM, Role.GUARDIAN.name())
                .issuedAt(past)
                .expiresAt(past.plusSeconds(60))
                .build();
        String expired = jwtEncoder.encode(JwtEncoderParameters.from(claims)).getTokenValue();

        mockMvc.perform(get("/api/guardians/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + expired))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void 보호자가_아닌_역할의_토큰으로_보호자_주소를_부르면_403과_FORBIDDEN을_돌려준다() throws Exception {
        // 아이 토큰(#4)이 생겼을 때를 가정한다. 아이 1번 토큰으로 보호자 1번 정보를 볼 수 없어야 한다.
        String childToken = tokenWith("1", "CHILD");

        mockMvc.perform(get("/api/guardians/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + childToken))
                .andExpect(status().isForbidden())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("FORBIDDEN"))
                .andExpect(jsonPath("$.instance").value("/api/guardians/me"));
    }

    @Test
    void 역할이_없는_토큰으로_보호자_주소를_부르면_403을_돌려준다() throws Exception {
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .subject("1")
                .issuedAt(now)
                .expiresAt(now.plusSeconds(600))
                .build();
        String noRoleToken = jwtEncoder.encode(JwtEncoderParameters.from(claims)).getTokenValue();

        mockMvc.perform(get("/api/guardians/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + noRoleToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    void 서명은_맞지만_sub가_숫자가_아니면_401과_UNAUTHORIZED를_돌려준다() throws Exception {
        String badSubjectToken = tokenWith("not-a-number", Role.GUARDIAN.name());

        mockMvc.perform(get("/api/guardians/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + badSubjectToken))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void 만료된_토큰을_붙여_로그인하면_열린_주소라도_401과_UNAUTHORIZED를_돌려준다() throws Exception {
        // 토큰 검증 필터가 permitAll 확인보다 먼저 돈다. README의 프론트엔드 규칙이 이 동작에 기대므로 고정해 둔다.
        Instant past = Instant.now().minusSeconds(600);
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .subject("1")
                .claim(JwtIssuer.ROLE_CLAIM, Role.GUARDIAN.name())
                .issuedAt(past)
                .expiresAt(past.plusSeconds(60))
                .build();
        String expired = jwtEncoder.encode(JwtEncoderParameters.from(claims)).getTokenValue();

        mockMvc.perform(post("/api/auth/guardian/login")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + expired)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"loginId": "parent01", "password": "password123"}
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void 보호자_토큰으로_아이_주소를_부르면_403과_FORBIDDEN을_돌려준다() throws Exception {
        // 보호자 1번 토큰의 sub로 아이 1번 정보를 보지 못하게 한다. 아이 API(#7)가 생기기 전에 미리 막는다.
        String guardianToken = tokenWith("1", Role.GUARDIAN.name());

        mockMvc.perform(get("/api/children/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + guardianToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    void 관리자_API는_토큰이_없으면_401() throws Exception {
        mockMvc.perform(get("/api/admin/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void 보호자_토큰으로_관리자_API를_부르면_403() throws Exception {
        mockMvc.perform(get("/api/admin/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenWith("1", Role.GUARDIAN.name())))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    void 아이_토큰으로_관리자_API를_부르면_403() throws Exception {
        mockMvc.perform(get("/api/admin/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenWith("1", Role.CHILD.name())))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    void 관리자_토큰으로_관리자_API를_부를_수_있다() throws Exception {
        Admin admin = adminRepository.findByLoginId("testadmin").orElseThrow();

        mockMvc.perform(get("/api/admin/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtIssuer.issueAccessToken(admin.getId(), Role.ADMIN)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(admin.getId()))
                .andExpect(jsonPath("$.loginId").value("testadmin"));
    }

    @Test
    void 관리자_토큰인데_계정이_없으면_401() throws Exception {
        mockMvc.perform(get("/api/admin/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenWith("999999999", Role.ADMIN.name())))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void 관리자_토큰으로_보호자_API를_부르면_403() throws Exception {
        String adminToken = tokenWith("1", Role.ADMIN.name());

        mockMvc.perform(get("/api/guardians/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
        mockMvc.perform(get("/api/guardians/me/events").header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    void 관리자_토큰으로_아이_API를_부르면_403() throws Exception {
        mockMvc.perform(get("/api/children/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenWith("1", Role.ADMIN.name())))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    void 관리자_로그인은_토큰_없이_부를_수_있다() throws Exception {
        mockMvc.perform(post("/api/auth/admin/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"loginId\": \"testadmin\", \"password\": \"test-admin-pass1\"}"))
                .andExpect(status().isOk());
    }

    private String tokenWith(String subject, String role) {
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .subject(subject)
                .claim(JwtIssuer.ROLE_CLAIM, role)
                .issuedAt(now)
                .expiresAt(now.plusSeconds(600))
                .build();
        return jwtEncoder.encode(JwtEncoderParameters.from(claims)).getTokenValue();
    }
}
