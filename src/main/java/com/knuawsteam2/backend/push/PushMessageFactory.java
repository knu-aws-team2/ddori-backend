package com.knuawsteam2.backend.push;

import com.knuawsteam2.backend.alert.ReplyStatus;
import java.util.List;

/**
 * Web Push 알림 본문을 만든다.
 * type은 SSE 이벤트 이름(alert-received, reply-changed, no-response)과 맞춘다.
 * 잠금 화면 노출을 막기 위해 재난문자 원문과 위치는 넣지 않는다.
 * childId 는 아이별로 보내는 보호자 푸시(reply-changed, no-response)에만 넣는다.
 * 보호자 새 알림은 보호자마다 한 번 묶어 보내고, 아이 푸시는 기기마다 주인이 하나라 넣지 않는다.
 */
public final class PushMessageFactory {

    public static final String TYPE_ALERT_RECEIVED = "alert-received";
    public static final String TYPE_REPLY_CHANGED = "reply-changed";
    public static final String TYPE_NO_RESPONSE = "no-response";

    public static final String CHILD_URL = "/child";
    public static final String GUARDIAN_URL = "/guardian";

    private PushMessageFactory() {
    }

    public static PushPayload alertReceivedForChild(Long alertId) {
        return new PushPayload(
                TYPE_ALERT_RECEIVED,
                alertId,
                null,
                "재난 알림이 왔어요",
                "눌러서 할 일을 확인해요.",
                CHILD_URL);
    }

    public static PushPayload alertReceivedForGuardian(Long alertId, List<String> childNames) {
        String target = formatChildNames(childNames);
        return new PushPayload(
                TYPE_ALERT_RECEIVED,
                alertId,
                null,
                "재난 알림이 갔어요",
                target + "에게 재난 알림이 갔어요.",
                GUARDIAN_URL);
    }

    public static PushPayload replyChangedForGuardian(
            Long alertId, Long childId, String childName, ReplyStatus status) {
        String statusLabel = status == ReplyStatus.HELP ? "도와줘요" : "괜찮아요";
        return new PushPayload(
                TYPE_REPLY_CHANGED,
                alertId,
                childId,
                "아이가 응답했어요",
                withSubjectParticle(childName) + " \"" + statusLabel + "\"를 눌렀어요.",
                GUARDIAN_URL);
    }

    public static PushPayload noResponseForChild(Long alertId) {
        return new PushPayload(
                TYPE_NO_RESPONSE,
                alertId,
                null,
                "아직 대답하지 않았어요",
                "괜찮은지 알려 줘요.",
                CHILD_URL);
    }

    public static PushPayload noResponseForGuardian(Long alertId, Long childId, String childName) {
        return new PushPayload(
                TYPE_NO_RESPONSE,
                alertId,
                childId,
                "아이가 아직 응답하지 않았어요",
                withSubjectParticle(childName) + " 아직 응답하지 않았어요.",
                GUARDIAN_URL);
    }

    static String formatChildNames(List<String> childNames) {
        if (childNames == null || childNames.isEmpty()) {
            return "아이";
        }
        String first = sanitizeName(childNames.getFirst());
        if (childNames.size() == 1) {
            return first;
        }
        return first + " 외 " + (childNames.size() - 1) + "명";
    }

    static String withSubjectParticle(String childName) {
        String name = sanitizeName(childName);
        char lastChar = name.charAt(name.length() - 1);
        if (lastChar >= 0xAC00 && lastChar <= 0xD7A3) {
            int jongseong = (lastChar - 0xAC00) % 28;
            return name + (jongseong != 0 ? "이" : "가");
        }
        // 끝 글자가 한글이 아니면(예: Tom, 민준2) 받침을 알 수 없어 두 조사를 함께 쓴다.
        return name + "(이)가";
    }

    private static String sanitizeName(String childName) {
        if (childName == null || childName.isBlank()) {
            return "아이";
        }
        return childName.trim();
    }
}
