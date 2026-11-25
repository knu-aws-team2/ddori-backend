package com.knuawsteam2.backend.account;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.knuawsteam2.backend.TestcontainersConfiguration;
import com.knuawsteam2.backend.global.security.JwtIssuer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@Transactional
class AuthControllerTest {

    private static final String SIGNUP_URL = "/api/auth/guardian/signup";
    private static final String LOGIN_URL = "/api/auth/guardian/login";

    @Autowired
    MockMvc mockMvc;

    @Autowired
    GuardianRepository guardianRepository;

    @Autowired
    PasswordEncoder passwordEncoder;

    @Autowired
    JwtDecoder jwtDecoder;

    @Test
    void 가입에_성공하면_201과_id를_돌려준다() throws Exception {
        String body = """
                {"loginId": "parent01", "password": "password123", "name": "김보호"}
                """;

        mockMvc.perform(post(SIGNUP_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber());

        assertThat(guardianRepository.existsByLoginId("parent01")).isTrue();
    }

    @Test
    void 가입_요청에_role을_넣어도_보호자로_가입된다() throws Exception {
        String signupBody = """
                {"loginId": "parent01", "password": "password123", "name": "김보호", "role": "ADMIN"}
                """;
        mockMvc.perform(post(SIGNUP_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(signupBody))
                .andExpect(status().isCreated());

        String loginBody = """
                {"loginId": "parent01", "password": "password123"}
                """;
        String response = mockMvc.perform(post(LOGIN_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        String token = JsonPath.read(response, "$.accessToken");
        assertThat(jwtDecoder.decode(token).getClaimAsString(JwtIssuer.ROLE_CLAIM)).isEqualTo("GUARDIAN");
    }

    @Test
    void 입력값이_규칙에_맞지_않으면_400과_필드별_에러를_돌려준다() throws Exception {
        String body = """
                {"loginId": "Parent!", "password": "123", "name": ""}
                """;

        mockMvc.perform(post(SIGNUP_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"))
                .andExpect(jsonPath("$.errors.length()").value(3))
                .andExpect(jsonPath("$.errors[*].field", containsInAnyOrder("loginId", "password", "name")));

        assertThat(guardianRepository.existsByLoginId("Parent!")).isFalse();
    }

    @Test
    void 비밀번호에_ASCII가_아닌_문자가_있으면_400을_돌려준다() throws Exception {
        // 한글 25자는 64자 이하지만 UTF-8로 75바이트라 BCrypt 제한(72바이트)을 넘는다.
        String body = """
                {"loginId": "parent01", "password": "가나다라마바사아자차카타파하가나다라마바사아자차카타", "name": "김보호"}
                """;

        mockMvc.perform(post(SIGNUP_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"))
                .andExpect(jsonPath("$.errors[0].field").value("password"));

        assertThat(guardianRepository.existsByLoginId("parent01")).isFalse();
    }

    @Test
    void 지원하지_않는_Content_Type이면_415와_상태_이름_code를_돌려준다() throws Exception {
        mockMvc.perform(post(SIGNUP_URL)
                        .contentType(MediaType.TEXT_PLAIN)
                        .content("parent01"))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("UNSUPPORTED_MEDIA_TYPE"));
    }

    @Test
    void JSON_형식이_깨지면_400과_INVALID_REQUEST_BODY를_돌려준다() throws Exception {
        mockMvc.perform(post(SIGNUP_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"loginId\":"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST_BODY"));
    }

    @Test
    void 이미_있는_아이디로_가입하면_409와_DUPLICATE_LOGIN_ID를_돌려준다() throws Exception {
        guardianRepository.save(new Guardian("parent01", "encoded-password", "김보호"));

        String body = """
                {"loginId": "parent01", "password": "password123", "name": "이보호"}
                """;

        mockMvc.perform(post(SIGNUP_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isConflict())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("DUPLICATE_LOGIN_ID"));

        assertThat(guardianRepository.count()).isEqualTo(1);
    }

    @Test
    void 로그인에_성공하면_200과_토큰을_돌려준다() throws Exception {
        guardianRepository.save(new Guardian("parent01", passwordEncoder.encode("password123"), "김보호"));

        String body = """
                {"loginId": "parent01", "password": "password123"}
                """;

        mockMvc.perform(post(LOGIN_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isString())
                .andExpect(jsonPath("$.expiresIn").value(86400));
    }

    @Test
    void 비밀번호가_틀려도_없는_아이디여도_같은_401_응답을_돌려준다() throws Exception {
        guardianRepository.save(new Guardian("parent01", passwordEncoder.encode("password123"), "김보호"));

        String wrongPassword = """
                {"loginId": "parent01", "password": "wrong-password"}
                """;
        String unknownLoginId = """
                {"loginId": "nobody01", "password": "password123"}
                """;

        for (String body : new String[] {wrongPassword, unknownLoginId}) {
            mockMvc.perform(post(LOGIN_URL)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isUnauthorized())
                    .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                    .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"))
                    .andExpect(jsonPath("$.detail").value("아이디 또는 비밀번호가 맞지 않아요."));
        }
    }

    @Test
    void 로그인_입력값이_비어_있으면_400과_INVALID_INPUT을_돌려준다() throws Exception {
        String body = """
                {"loginId": "", "password": ""}
                """;

        mockMvc.perform(post(LOGIN_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"))
                .andExpect(jsonPath("$.errors[*].field", containsInAnyOrder("loginId", "password")));
    }
}
