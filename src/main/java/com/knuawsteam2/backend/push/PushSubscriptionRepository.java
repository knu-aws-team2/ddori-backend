package com.knuawsteam2.backend.push;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PushSubscriptionRepository extends JpaRepository<PushSubscription, Long> {

    Optional<PushSubscription> findByEndpoint(String endpoint);

    List<PushSubscription> findAllByChildIdOrderByIdAsc(Long childId);

    List<PushSubscription> findAllByGuardianIdOrderByIdAsc(Long guardianId);

    List<PushSubscription> findAllByChildIdInOrderByIdAsc(Collection<Long> childIds);

    List<PushSubscription> findAllByGuardianIdInOrderByIdAsc(Collection<Long> guardianIds);

    /**
     * 같은 endpoint가 이미 있으면 주인과 키를 한 번의 SQL로 덮어쓴다.
     * 동시 등록 요청에도 UNIQUE 충돌이 나지 않는다.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = """
            INSERT INTO push_subscription (endpoint, p256dh, auth, child_id, guardian_id, created_at, updated_at)
            VALUES (:endpoint, :p256dh, :auth, :childId, :guardianId, :now, :now)
            ON CONFLICT (endpoint) DO UPDATE
            SET p256dh = EXCLUDED.p256dh,
                auth = EXCLUDED.auth,
                child_id = EXCLUDED.child_id,
                guardian_id = EXCLUDED.guardian_id,
                updated_at = EXCLUDED.updated_at
            """, nativeQuery = true)
    void upsert(
            @Param("endpoint") String endpoint,
            @Param("p256dh") String p256dh,
            @Param("auth") String auth,
            @Param("childId") Long childId,
            @Param("guardianId") Long guardianId,
            @Param("now") Instant now);

    long deleteByEndpointAndChildId(String endpoint, Long childId);

    long deleteByEndpointAndGuardianId(String endpoint, Long guardianId);

    /**
     * 404/410으로 만료된 구독을 지운다. 전송 도중 새 키로 재구독했다면 지우지 않도록 키까지 일치할 때만 지운다.
     */
    long deleteByEndpointAndP256dhAndAuth(String endpoint, String p256dh, String auth);
}
