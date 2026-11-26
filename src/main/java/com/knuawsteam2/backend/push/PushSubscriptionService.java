package com.knuawsteam2.backend.push;

import com.knuawsteam2.backend.account.ChildRepository;
import com.knuawsteam2.backend.account.GuardianRepository;
import com.knuawsteam2.backend.global.exception.BusinessException;
import com.knuawsteam2.backend.global.exception.ErrorCode;
import com.knuawsteam2.backend.global.security.Role;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Web Push VAPID 공개키 조회와 기기 구독 저장·삭제를 맡는다. */
@Service
@RequiredArgsConstructor
public class PushSubscriptionService {

    private final PushProperties properties;
    private final PushSubscriptionRepository pushSubscriptionRepository;
    private final ChildRepository childRepository;
    private final GuardianRepository guardianRepository;

    public PushPublicKeyResponse publicKey() {
        if (!properties.enabled()) {
            throw new PushUnavailableException();
        }
        return new PushPublicKeyResponse(properties.vapid().publicKey());
    }

    /**
     * 현재 토큰 주인(아이 또는 보호자)에게 구독을 저장한다. 같은 endpoint가 있으면 주인과 키를 덮어쓴다.
     */
    @Transactional
    public void save(Role role, Long userId, PushSubscriptionRequest request) {
        Long childId = null;
        Long guardianId = null;
        if (role == Role.CHILD) {
            if (!childRepository.existsById(userId)) {
                throw new BusinessException(ErrorCode.UNAUTHORIZED);
            }
            childId = userId;
        } else if (role == Role.GUARDIAN) {
            if (!guardianRepository.existsById(userId)) {
                throw new BusinessException(ErrorCode.UNAUTHORIZED);
            }
            guardianId = userId;
        } else {
            throw new BusinessException(ErrorCode.FORBIDDEN);
        }
        Instant now = Instant.now().truncatedTo(ChronoUnit.MICROS);
        pushSubscriptionRepository.upsert(
                request.endpoint().trim(),
                request.keys().p256dh().trim(),
                request.keys().auth().trim(),
                childId,
                guardianId,
                now);
    }

    /**
     * 현재 토큰 주인이 가진 해당 endpoint 구독을 지운다. 이미 없거나 남의 구독이면 조용히 끝낸다.
     */
    @Transactional
    public void delete(Role role, Long userId, String endpoint) {
        String trimmed = endpoint.trim();
        if (role == Role.CHILD) {
            pushSubscriptionRepository.deleteByEndpointAndChildId(trimmed, userId);
        } else if (role == Role.GUARDIAN) {
            pushSubscriptionRepository.deleteByEndpointAndGuardianId(trimmed, userId);
        } else {
            throw new BusinessException(ErrorCode.FORBIDDEN);
        }
    }

    /** 404/410 응답을 받은 만료 구독을 지운다. */
    @Transactional
    public void deleteExpired(PushSubscription subscription) {
        pushSubscriptionRepository.deleteByEndpointAndP256dhAndAuth(
                subscription.getEndpoint(),
                subscription.getP256dh(),
                subscription.getAuth());
    }
}
