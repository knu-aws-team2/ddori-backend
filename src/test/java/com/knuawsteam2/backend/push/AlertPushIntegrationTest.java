package com.knuawsteam2.backend.push;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.atLeast;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.knuawsteam2.backend.TestcontainersConfiguration;
import com.knuawsteam2.backend.account.Child;
import com.knuawsteam2.backend.account.ChildRepository;
import com.knuawsteam2.backend.account.Guardian;
import com.knuawsteam2.backend.account.GuardianRepository;
import com.knuawsteam2.backend.alert.AlertRemindedEvent;
import com.knuawsteam2.backend.alert.AlertReminder;
import com.knuawsteam2.backend.alert.AlertReminderRepository;
import com.knuawsteam2.backend.alert.AlertReminderService;
import com.knuawsteam2.backend.alert.AlertReply;
import com.knuawsteam2.backend.alert.AlertReplyRepository;
import com.knuawsteam2.backend.alert.AlertReplyRequest;
import com.knuawsteam2.backend.alert.AlertReplyService;
import com.knuawsteam2.backend.alert.DisasterAlert;
import com.knuawsteam2.backend.alert.DisasterAlertRepository;
import com.knuawsteam2.backend.alert.DisasterAlertService;
import com.knuawsteam2.backend.alert.DisasterMessage;
import com.knuawsteam2.backend.alert.ReplyLocation;
import com.knuawsteam2.backend.alert.ReplyStatus;
import com.knuawsteam2.backend.global.security.Role;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 커밋 뒤 pushExecutor 스레드에서 도는 Web Push 리스너 통합 테스트.
 * @Transactional 없이 실제 커밋 흐름을 타고, 테스트마다 만든 데이터를 직접 정리한다.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class AlertPushIntegrationTest {

    static final String DAEGU = "대구광역시 북구";
    static final String SEOUL = "서울특별시 종로구";
    static final ReplyLocation LOCATION = new ReplyLocation(35.8858, 128.5828, 25.0);
    static final ReplyLocation MOVED = new ReplyLocation(35.8860, 128.5830, 18.0);

    @Autowired
    GuardianRepository guardianRepository;

    @Autowired
    ChildRepository childRepository;

    @Autowired
    PushSubscriptionRepository pushSubscriptionRepository;

    @Autowired
    DisasterAlertRepository disasterAlertRepository;

    @Autowired
    AlertReminderRepository alertReminderRepository;

    @Autowired
    AlertReplyRepository alertReplyRepository;

    @Autowired
    DisasterAlertService disasterAlertService;

    @Autowired
    AlertReplyService alertReplyService;

    @Autowired
    AlertReminderService alertReminderService;

    @Autowired
    JdbcTemplate jdbcTemplate;

    @Autowired
    PushSubscriptionService pushSubscriptionService;

    @Autowired
    ApplicationEventPublisher eventPublisher;

    @Autowired
    TransactionTemplate transactionTemplate;

    @MockitoBean
    WebPushClient webPushClient;

    List<SentPush> sentPushes;
    Guardian guardianA;
    Guardian guardianB;
    Child childA;
    Child childB;

    record SentPush(String endpoint, String payloadJson, PushUrgency urgency) {
    }

    @BeforeEach
    void setUp() {
        sentPushes = new CopyOnWriteArrayList<>();
        when(webPushClient.isEnabled()).thenReturn(true);
        when(webPushClient.send(any(), any(), any())).thenAnswer(invocation -> {
            PushSubscription sub = invocation.getArgument(0);
            String payload = invocation.getArgument(1);
            PushUrgency urgency = invocation.getArgument(2);
            sentPushes.add(new SentPush(sub.getEndpoint(), payload, urgency));
            return PushSendResult.SUCCESS;
        });

        guardianA = guardianRepository.save(new Guardian("push-int-a", "encoded-password", "김보호"));
        guardianB = guardianRepository.save(new Guardian("push-int-b", "encoded-password", "이보호"));
        childA = childRepository.save(new Child(guardianA, "김아이", DAEGU));
        childB = childRepository.save(new Child(guardianB, "이아이", SEOUL));
    }

    @AfterEach
    void cleanUp() {
        pushSubscriptionRepository.deleteAll();
        alertReplyRepository.deleteAll();
        jdbcTemplate.update("DELETE FROM alert_reminder");
        disasterAlertRepository.deleteAll();
        childRepository.deleteAll();
        guardianRepository.deleteAll();
    }

    private PushSubscription subscribeChild(Child child, String endpoint) {
        return pushSubscriptionRepository.save(PushSubscription.forChild(child, endpoint, "p256dh", "auth"));
    }

    private PushSubscription subscribeGuardian(Guardian guardian, String endpoint) {
        return pushSubscriptionRepository.save(PushSubscription.forGuardian(guardian, endpoint, "p256dh", "auth"));
    }

    private DisasterAlert receive(String serial, String region) {
        return receive(serial, region, Instant.now());
    }

    private DisasterAlert receive(String serial, String region, Instant issuedAt) {
        return disasterAlertService.receive(new DisasterMessage(
                serial, "원문 재난문자 비밀내용", region, "긴급재난", "지진", issuedAt)).alert();
    }

    @Test
    void 새_재난_알림이_생기면_지역이_맞는_아이와_보호자_구독으로_푸시가_간다() {
        subscribeChild(childA, "https://push.example/child-a-1");
        subscribeChild(childA, "https://push.example/child-a-2");
        subscribeGuardian(guardianA, "https://push.example/guardian-a-1");
        subscribeChild(childB, "https://push.example/child-b-seoul");
        subscribeGuardian(guardianB, "https://push.example/guardian-b-seoul");

        DisasterAlert alert = receive("SN-PUSH-1", DAEGU);

        await().atMost(Duration.ofSeconds(5)).untilAsserted(() -> assertThat(sentPushes).hasSize(3));

        assertThat(sentPushes)
                .extracting(SentPush::endpoint)
                .containsExactlyInAnyOrder(
                        "https://push.example/child-a-1",
                        "https://push.example/child-a-2",
                        "https://push.example/guardian-a-1");
        assertThat(sentPushes).allSatisfy(sent -> {
            assertThat(sent.urgency()).isEqualTo(PushUrgency.HIGH);
            assertThat(sent.payloadJson())
                    .contains("\"type\":\"alert-received\"")
                    .contains("\"alertId\":" + alert.getId())
                    .doesNotContain("원문 재난문자")
                    .doesNotContain(DAEGU)
                    .doesNotContain("childId");
        });
        assertThat(sentPushes).filteredOn(s -> s.endpoint().contains("child-a"))
                .allSatisfy(s -> assertThat(s.payloadJson())
                        .contains("\"url\":\"/child\"")
                        .contains("재난 알림이 왔어요"));
        assertThat(sentPushes).filteredOn(s -> s.endpoint().contains("guardian-a"))
                .singleElement()
                .satisfies(s -> assertThat(s.payloadJson())
                        .contains("\"url\":\"/guardian\"")
                        .contains("김아이에게 재난 알림이 갔어요."));
    }

    @Test
    void 한_보호자의_아이_둘이_대상이면_보호자에게는_한_번만_간다() {
        Child sibling = childRepository.save(new Child(guardianA, "김동생", DAEGU));
        subscribeChild(childA, "https://push.example/child-a");
        subscribeChild(sibling, "https://push.example/child-sibling");
        subscribeGuardian(guardianA, "https://push.example/guardian-a");

        receive("SN-PUSH-2", DAEGU);

        await().atMost(Duration.ofSeconds(5)).untilAsserted(() -> assertThat(sentPushes).hasSize(3));
        assertThat(sentPushes).filteredOn(s -> s.endpoint().equals("https://push.example/guardian-a"))
                .singleElement()
                .satisfies(s -> assertThat(s.payloadJson()).contains("김아이 외 1명에게 재난 알림이 갔어요."));
    }

    @Test
    void 같은_일련번호를_다시_받으면_푸시를_다시_보내지_않는다() {
        subscribeChild(childA, "https://push.example/child-a");
        subscribeGuardian(guardianA, "https://push.example/guardian-a");

        DisasterAlert first = receive("SN-PUSH-DUP", DAEGU);
        receive("SN-PUSH-DUP", DAEGU);
        DisasterAlert next = receive("SN-PUSH-NEXT", DAEGU);

        // 두 알림의 아이와 보호자 발송(2 + 2)이 모두 끝날 때까지 기다린 뒤, 중복 발송이 늦게 오지 않는지 잠시 더 본다.
        await().atMost(Duration.ofSeconds(5)).untilAsserted(() -> assertThat(sentPushes).hasSize(4));
        await().during(Duration.ofMillis(500)).atMost(Duration.ofSeconds(2))
                .untilAsserted(() -> assertThat(sentPushes).hasSize(4));
        assertThat(sentPushes).filteredOn(s -> s.payloadJson().contains("\"alertId\":" + next.getId())).hasSize(2);

        long firstCount = sentPushes.stream()
                .filter(s -> s.payloadJson().contains("\"alertId\":" + first.getId()))
                .count();
        assertThat(firstCount).isEqualTo(2);
    }

    @Test
    void 아이가_응답하거나_상태를_바꾸면_보호자에게_가고_위치만_바뀌면_가지_않는다() {
        DisasterAlert alert = disasterAlertRepository.save(new DisasterAlert(new DisasterMessage(
                "SN-PUSH-REPLY", "원문", DAEGU, "긴급재난", "지진", Instant.now())));
        subscribeGuardian(guardianA, "https://push.example/guardian-a");

        // 첫 응답 HELP -> 발송 (HIGH)
        alertReplyService.reply(childA.getId(), alert.getId(), new AlertReplyRequest(ReplyStatus.HELP, LOCATION));
        await().atMost(Duration.ofSeconds(5)).untilAsserted(() -> assertThat(sentPushes).hasSize(1));
        assertThat(sentPushes.getFirst().urgency()).isEqualTo(PushUrgency.HIGH);
        assertThat(sentPushes.getFirst().payloadJson())
                .contains("\"type\":\"reply-changed\"")
                .contains("\"url\":\"/guardian\"")
                .contains("도와줘요")
                .contains("\"childId\":" + childA.getId())
                .doesNotContain("35.8858")
                .doesNotContain("128.5828");

        // 위치만 변경 -> 발송 안 함
        alertReplyService.reply(childA.getId(), alert.getId(), new AlertReplyRequest(ReplyStatus.HELP, MOVED));

        // SAFE로 변경 -> 발송 (NORMAL)
        alertReplyService.reply(childA.getId(), alert.getId(), new AlertReplyRequest(ReplyStatus.SAFE, null));
        await().atMost(Duration.ofSeconds(5)).untilAsserted(() -> assertThat(sentPushes).hasSize(2));
        assertThat(sentPushes.get(1).urgency()).isEqualTo(PushUrgency.NORMAL);
        assertThat(sentPushes.get(1).payloadJson()).contains("괜찮아요");
    }

    @Test
    void 한_보호자의_아이_둘이_응답하면_보호자_푸시마다_어느_아이인지_담긴다() {
        Child sibling = childRepository.save(new Child(guardianA, "김동생", DAEGU));
        DisasterAlert alert = disasterAlertRepository.save(new DisasterAlert(new DisasterMessage(
                "SN-PUSH-SIBLINGS", "원문", DAEGU, "긴급재난", "지진", Instant.now())));
        subscribeGuardian(guardianA, "https://push.example/guardian-a");

        alertReplyService.reply(childA.getId(), alert.getId(), new AlertReplyRequest(ReplyStatus.HELP, LOCATION));
        alertReplyService.reply(sibling.getId(), alert.getId(), new AlertReplyRequest(ReplyStatus.SAFE, null));

        await().atMost(Duration.ofSeconds(5)).untilAsserted(() -> assertThat(sentPushes).hasSize(2));
        assertThat(sentPushes)
                .extracting(SentPush::payloadJson)
                .anySatisfy(json -> assertThat(json).contains("\"childId\":" + childA.getId()).contains("도와줘요"))
                .anySatisfy(json -> assertThat(json).contains("\"childId\":" + sibling.getId()).contains("괜찮아요"));
    }

    @Test
    void 재알림_회차마다_응답_없는_아이와_보호자에게_푸시가_간다() {
        Child repliedChild = childRepository.save(new Child(guardianB, "응답아이", DAEGU));
        DisasterAlert alert = disasterAlertRepository.save(new DisasterAlert(new DisasterMessage(
                "SN-PUSH-REMIND", "원문", DAEGU, "긴급재난", "지진", Instant.now())));
        alertReminderRepository.save(new AlertReminder(alert, childA));
        alertReminderRepository.save(new AlertReminder(alert, repliedChild));
        alertReplyRepository.save(new AlertReply(repliedChild, alert, ReplyStatus.SAFE, null, Instant.now()));

        subscribeChild(childA, "https://push.example/child-a");
        subscribeGuardian(guardianA, "https://push.example/guardian-a");
        subscribeChild(repliedChild, "https://push.example/child-replied");
        subscribeGuardian(guardianB, "https://push.example/guardian-b");

        alertReminderService.fire(alert.getId(), 1, Instant.now());
        await().atMost(Duration.ofSeconds(5)).untilAsserted(() -> assertThat(sentPushes).hasSize(2));

        alertReminderService.fire(alert.getId(), 2, Instant.now());
        await().atMost(Duration.ofSeconds(5)).untilAsserted(() -> assertThat(sentPushes).hasSize(4));

        assertThat(sentPushes)
                .extracting(SentPush::endpoint)
                .containsOnly("https://push.example/child-a", "https://push.example/guardian-a");
        assertThat(sentPushes).allSatisfy(sent -> {
            assertThat(sent.urgency()).isEqualTo(PushUrgency.HIGH);
            assertThat(sent.payloadJson()).contains("\"type\":\"no-response\"");
        });
        assertThat(sentPushes).filteredOn(s -> s.endpoint().contains("guardian-a"))
                .allSatisfy(s -> assertThat(s.payloadJson()).contains("\"childId\":" + childA.getId()));
        assertThat(sentPushes).filteredOn(s -> s.endpoint().contains("child-a"))
                .allSatisfy(s -> assertThat(s.payloadJson()).doesNotContain("childId"));
    }

    @Test
    void 만료된_구독이_GONE이면_지워지고_다른_구독은_계속_받는다() {
        subscribeChild(childA, "https://push.example/expired-device");
        subscribeChild(childA, "https://push.example/active-device");

        doAnswer(invocation -> {
            PushSubscription sub = invocation.getArgument(0);
            String payload = invocation.getArgument(1);
            PushUrgency urgency = invocation.getArgument(2);
            sentPushes.add(new SentPush(sub.getEndpoint(), payload, urgency));
            if (sub.getEndpoint().contains("expired-device")) {
                return PushSendResult.GONE;
            }
            return PushSendResult.SUCCESS;
        }).when(webPushClient).send(any(), any(), any());

        receive("SN-PUSH-GONE", DAEGU);

        await().atMost(Duration.ofSeconds(5)).untilAsserted(() -> {
            assertThat(sentPushes).hasSize(2);
            assertThat(pushSubscriptionRepository.findByEndpoint("https://push.example/expired-device")).isEmpty();
        });
        assertThat(pushSubscriptionRepository.findByEndpoint("https://push.example/active-device")).isPresent();
    }

    @Test
    void 푸시_발송이_실패해도_알림과_응답_저장에_영향을_주지_않는다() {
        subscribeChild(childA, "https://push.example/broken-device");
        subscribeGuardian(guardianA, "https://push.example/guardian-broken");
        doThrow(new RuntimeException("네트워크 장애")).when(webPushClient).send(any(), any(), any());

        DisasterAlert alert = receive("SN-PUSH-ERR", DAEGU);
        alertReplyService.reply(childA.getId(), alert.getId(), new AlertReplyRequest(ReplyStatus.SAFE, null));

        // 비동기 리스너가 실제로 발송을 시도해 예외를 받을 때까지 기다린다(아이 1 + 보호자 1 + 응답 보호자 1).
        verify(webPushClient, timeout(5000).atLeast(3)).send(any(), any(), any());
        assertThat(disasterAlertRepository.findById(alert.getId())).isPresent();
        assertThat(alertReplyRepository.findByChildIdAndAlertId(childA.getId(), alert.getId())).isPresent();
        assertThat(pushSubscriptionRepository.findByEndpoint("https://push.example/broken-device")).isPresent();
    }

    @Test
    void 재알림을_보내기_전에_아이가_응답했으면_그_아이와_보호자에게는_보내지_않는다() {
        Child lateReplier = childRepository.save(new Child(guardianB, "늦은응답", DAEGU));
        DisasterAlert alert = disasterAlertRepository.save(new DisasterAlert(new DisasterMessage(
                "SN-PUSH-RACE", "원문", DAEGU, "긴급재난", "지진", Instant.now())));
        subscribeChild(childA, "https://push.example/child-a");
        subscribeGuardian(guardianA, "https://push.example/guardian-a");
        subscribeChild(lateReplier, "https://push.example/child-late");
        subscribeGuardian(guardianB, "https://push.example/guardian-b");

        // fire 가 응답 목록을 읽은 뒤 커밋 전에 아이가 응답한 상황: 이벤트는 났지만 응답이 이미 있다.
        alertReplyRepository.save(new AlertReply(lateReplier, alert, ReplyStatus.SAFE, null, Instant.now()));
        Instant now = Instant.now();
        transactionTemplate.executeWithoutResult(status -> {
            eventPublisher.publishEvent(new AlertRemindedEvent(
                    alert.getId(), lateReplier.getId(), guardianB.getId(), 1, 2, now, false));
            eventPublisher.publishEvent(new AlertRemindedEvent(
                    alert.getId(), childA.getId(), guardianA.getId(), 1, 2, now, false));
        });

        await().atMost(Duration.ofSeconds(5)).untilAsserted(() -> assertThat(sentPushes).hasSize(2));
        await().during(Duration.ofMillis(500)).atMost(Duration.ofSeconds(2))
                .untilAsserted(() -> assertThat(sentPushes).hasSize(2));
        assertThat(sentPushes)
                .extracting(SentPush::endpoint)
                .containsExactlyInAnyOrder("https://push.example/child-a", "https://push.example/guardian-a");
    }

    @Test
    void 보내는_사이_새_키로_다시_구독했으면_만료_구독으로_지우지_않는다() {
        String endpoint = "https://push.example/resubscribed";
        PushSubscription stale = subscribeChild(childA, endpoint);

        byte[] newKey = new byte[65];
        newKey[0] = 0x04;
        newKey[1] = 0x07;
        byte[] newAuth = new byte[16];
        newAuth[0] = 0x07;
        Base64.Encoder encoder = Base64.getUrlEncoder().withoutPadding();
        pushSubscriptionService.save(Role.CHILD, childA.getId(), new PushSubscriptionRequest(
                endpoint, new PushSubscriptionRequest.Keys(encoder.encodeToString(newKey), encoder.encodeToString(newAuth))));

        pushSubscriptionService.deleteExpired(stale);

        assertThat(pushSubscriptionRepository.findByEndpoint(endpoint)).isPresent();
    }

    @Test
    void 아이_등록_이전에_발송된_알림이_뒤늦게_들어오면_푸시가_가지_않는다() {
        subscribeChild(childA, "https://push.example/child-a");
        subscribeGuardian(guardianA, "https://push.example/guardian-a");

        DisasterAlert oldAlert = receive("SN-PUSH-OLD", DAEGU, Instant.now().minus(Duration.ofMinutes(30)));
        DisasterAlert freshAlert = receive("SN-PUSH-NEW", DAEGU, Instant.now());

        await().atMost(Duration.ofSeconds(5)).untilAsserted(() -> assertThat(sentPushes).hasSize(2));
        assertThat(sentPushes).allSatisfy(sent -> assertThat(sent.payloadJson())
                .contains("\"alertId\":" + freshAlert.getId())
                .doesNotContain("\"alertId\":" + oldAlert.getId()));
    }
}
