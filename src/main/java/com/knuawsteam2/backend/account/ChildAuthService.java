package com.knuawsteam2.backend.account;

import com.knuawsteam2.backend.global.security.JwtIssuer;
import com.knuawsteam2.backend.global.security.JwtProperties;
import com.knuawsteam2.backend.global.security.Role;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ChildAuthService {

    private final ChildRepository childRepository;
    private final JwtIssuer jwtIssuer;
    private final JwtProperties jwtProperties;

    // readOnly가 아니다. 코드를 지우는 변경이 커밋돼야 하고, 잠금(FOR UPDATE)도 트랜잭션 안에서만 걸린다.
    @Transactional
    public LoginResponse login(ChildLoginRequest request) {
        // 코드로 아이를 찾으면서 그 줄을 잠근다. 같은 코드로 동시에 들어온 요청은 여기서 기다린다.
        Child child = childRepository.findByLinkCode(request.linkCode())
                .filter(found -> found.canLoginWithLinkCode(Instant.now()))
                .orElseThrow(InvalidLinkCodeException::new);

        // 한 번 쓴 코드는 버린다. save()를 부르지 않아도 트랜잭션이 끝날 때 바뀐 값이 UPDATE된다.
        child.consumeLinkCode();

        String accessToken = jwtIssuer.issueAccessToken(child.getId(), Role.CHILD);
        return new LoginResponse(accessToken, jwtProperties.expiryOf(Role.CHILD).toSeconds());
    }
}
