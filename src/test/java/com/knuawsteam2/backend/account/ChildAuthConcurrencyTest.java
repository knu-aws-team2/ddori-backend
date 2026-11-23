package com.knuawsteam2.backend.account;

import static org.assertj.core.api.Assertions.assertThat;

import com.knuawsteam2.backend.TestcontainersConfiguration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

/**
 * 여러 스레드가 각자 트랜잭션을 커밋해야 해서 @Transactional(테스트 후 롤백)을 쓰지 않는다.
 * 대신 만든 데이터를 직접 지운다.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class ChildAuthConcurrencyTest {

    private static final int THREADS = 5;

    @Autowired
    ChildAuthService childAuthService;

    @Autowired
    ChildRepository childRepository;

    @Autowired
    GuardianRepository guardianRepository;

    Guardian guardian;
    Child child;

    @AfterEach
    void tearDown() {
        childRepository.deleteById(child.getId());
        guardianRepository.deleteById(guardian.getId());
    }

    @Test
    void 같은_코드로_동시에_로그인해도_한_번만_성공한다() throws Exception {
        guardian = guardianRepository.save(new Guardian("concurrency01", "encoded-password", "김보호"));
        Child newChild = new Child(guardian, "김아이");
        newChild.issueLinkCode("654321", Instant.now().plusSeconds(600));
        child = childRepository.save(newChild);

        ExecutorService executor = Executors.newFixedThreadPool(THREADS);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Boolean>> results = new ArrayList<>();
        for (int i = 0; i < THREADS; i++) {
            results.add(executor.submit(() -> {
                start.await();  // 모든 스레드가 준비되면 한꺼번에 출발한다.
                try {
                    childAuthService.login(new ChildLoginRequest("654321"));
                    return true;
                } catch (InvalidLinkCodeException e) {
                    return false;
                }
            }));
        }
        start.countDown();

        int successCount = 0;
        for (Future<Boolean> result : results) {
            if (result.get()) {
                successCount++;
            }
        }
        executor.shutdown();

        assertThat(successCount).isEqualTo(1);
    }
}
