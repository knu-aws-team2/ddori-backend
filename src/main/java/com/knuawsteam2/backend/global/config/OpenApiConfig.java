package com.knuawsteam2.backend.global.config;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.servers.Server;
import org.springframework.context.annotation.Configuration;

/**
 * Swagger의 Try it out이 부를 서버 주소를 문서를 연 주소로 둔다.
 * 기본값은 요청의 Host로 주소를 만든다. 배포 서버에서는 CloudFront가 Host를 EC2 주소로 바꿔서
 * http://ec2-...로 잡히고, 브라우저에서 그 주소로는 접속할 수 없다.
 */
@Configuration
@OpenAPIDefinition(servers = @Server(url = "/", description = "이 문서를 연 서버"))
public class OpenApiConfig {
}
