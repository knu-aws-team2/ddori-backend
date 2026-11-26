package com.knuawsteam2.backend.global.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
public class SecurityConfig {

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http,
            ProblemDetailAuthenticationEntryPoint authenticationEntryPoint,
            ProblemDetailAccessDeniedHandler accessDeniedHandler) throws Exception {
        http
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session
                        .sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        // 로그인 없이 부를 API는 경로 단위로 하나씩 연다.
                        .requestMatchers(HttpMethod.POST, "/api/auth/guardian/signup").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/auth/guardian/login").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/auth/child/login").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/auth/admin/login").permitAll()
                        .requestMatchers("/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**").permitAll()
                        .requestMatchers("/error").permitAll()
                        // 배포 스크립트의 서버 상태 확인. 세부 내용은 숨긴다(application.yml management).
                        .requestMatchers(HttpMethod.GET, "/actuator/health").permitAll()
                        // 시연용 모의 재난문자 API. 배포 서버에서 아무나 알림을 만들고 외부 AI 호출을 일으키지 못하게 관리자만 부른다.
                        .requestMatchers("/api/mock/**").hasRole(Role.ADMIN.name())
                        // 관리자 API는 관리자 토큰만 부른다. 다른 역할 토큰의 sub로 관리자 정보를 보지 못하게 한다.
                        .requestMatchers("/api/admin/**").hasRole(Role.ADMIN.name())
                        // 보호자 API는 보호자 토큰만 부른다. 아이 토큰의 sub(아이 id)로 보호자 정보를 보지 못하게 한다.
                        .requestMatchers("/api/guardians/**").hasRole(Role.GUARDIAN.name())
                        // 아이 API는 아이 토큰만 부른다. 보호자 토큰의 sub(보호자 id)로 아이 정보를 보지 못하게 한다.
                        .requestMatchers("/api/children/**").hasRole(Role.CHILD.name())
                        // Web Push 구독 API는 아이와 보호자 토큰만 부른다. 관리자 토큰은 403이다.
                        .requestMatchers("/api/push/**").hasAnyRole(Role.GUARDIAN.name(), Role.CHILD.name())
                        .anyRequest().authenticated())
                // Authorization: Bearer 헤더의 JWT를 JwtDecoder(JwtConfig)로 검증한다.
                // 토큰이 잘못되면 기본 처리기 대신 우리 진입점이 ProblemDetail 401로 응답한다.
                .oauth2ResourceServer(oauth2 -> oauth2
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(jwtAuthenticationConverter()))
                        .authenticationEntryPoint(authenticationEntryPoint)
                        .accessDeniedHandler(accessDeniedHandler))
                // 토큰 없이 보호된 주소를 부를 때도 같은 진입점이, 역할이 맞지 않을 때는 같은 403 처리기가 응답한다.
                .exceptionHandling(exception -> exception
                        .authenticationEntryPoint(authenticationEntryPoint)
                        .accessDeniedHandler(accessDeniedHandler));
        return http.build();
    }

    /**
     * 토큰의 role 클레임을 Spring Security 권한으로 바꾼다. (예: "GUARDIAN" → "ROLE_GUARDIAN")
     * 기본 설정은 scope 클레임을 읽어서 바꿔 준다.
     */
    private JwtAuthenticationConverter jwtAuthenticationConverter() {
        JwtGrantedAuthoritiesConverter authoritiesConverter = new JwtGrantedAuthoritiesConverter();
        authoritiesConverter.setAuthoritiesClaimName(JwtIssuer.ROLE_CLAIM);
        authoritiesConverter.setAuthorityPrefix("ROLE_");

        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(authoritiesConverter);
        return converter;
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();
    }
}
