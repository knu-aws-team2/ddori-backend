package com.knuawsteam2.backend.global.aws;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.http.HttpMethod.GET;
import static org.springframework.test.web.client.ExpectedCount.once;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class MantleAuthInterceptorTest {

    private static final String TEST_URL = "https://mantle.test/v1/models";

    @Test
    void 수동_API_키가_있으면_토큰_생성기를_부르지_않고_Bearer_헤더를_붙인다() {
        AtomicInteger supplierCalls = new AtomicInteger();
        MantleTokenProvider tokenProvider = new MantleTokenProvider("  manual-key  ", () -> {
            supplierCalls.incrementAndGet();
            return "dynamic-token";
        });

        RestClient.Builder builder = RestClient.builder()
                .requestInterceptor(new MantleAuthInterceptor(tokenProvider));
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        RestClient client = builder.build();

        server.expect(once(), requestTo(TEST_URL))
                .andExpect(method(GET))
                .andExpect(header(AUTHORIZATION, "Bearer manual-key"))
                .andRespond(withSuccess("{}", MediaType.APPLICATION_JSON));

        client.get().uri(TEST_URL).retrieve().toBodilessEntity();

        server.verify();
        assertThat(supplierCalls.get()).isZero();
    }

    @Test
    void 수동_API_키가_없으면_매_요청마다_공급자에서_토큰을_받아_Bearer_헤더를_붙인다() {
        AtomicInteger supplierCalls = new AtomicInteger();
        MantleTokenProvider tokenProvider =
                new MantleTokenProvider("   ", () -> "token-" + supplierCalls.incrementAndGet());

        RestClient.Builder builder = RestClient.builder()
                .requestInterceptor(new MantleAuthInterceptor(tokenProvider));
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        RestClient client = builder.build();

        server.expect(once(), requestTo(TEST_URL))
                .andExpect(method(GET))
                .andExpect(header(AUTHORIZATION, "Bearer token-1"))
                .andRespond(withSuccess("{}", MediaType.APPLICATION_JSON));
        server.expect(once(), requestTo(TEST_URL))
                .andExpect(method(GET))
                .andExpect(header(AUTHORIZATION, "Bearer token-2"))
                .andRespond(withSuccess("{}", MediaType.APPLICATION_JSON));

        client.get().uri(TEST_URL).retrieve().toBodilessEntity();
        client.get().uri(TEST_URL).retrieve().toBodilessEntity();

        server.verify();
        assertThat(supplierCalls.get()).isEqualTo(2);
    }

    @Test
    void 토큰이_비어_있으면_요청을_보내지_않고_예외가_난다() {
        MantleTokenProvider tokenProvider = new MantleTokenProvider(null, () -> "   ");

        RestClient.Builder builder = RestClient.builder()
                .requestInterceptor(new MantleAuthInterceptor(tokenProvider));
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        RestClient client = builder.build();

        assertThatThrownBy(() -> client.get().uri(TEST_URL).retrieve().toBodilessEntity())
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Bedrock Mantle 인증 토큰을 생성할 수 없습니다.");

        server.verify();
    }
}
