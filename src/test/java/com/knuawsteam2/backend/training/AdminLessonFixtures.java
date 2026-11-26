package com.knuawsteam2.backend.training;

import java.util.List;

/** 실제 earthquake.md 원문으로 검증을 통과하는 저장 요청 예시. */
final class AdminLessonFixtures {

    private AdminLessonFixtures() {}

    static AdminQuestionRequest ox(String question) {
        return new AdminQuestionRequest(
                QuestionType.OX, question, List.of("O", "X"), List.of("O"), "몸을 먼저 보호해요",
                "earthquake.md", "탁자 아래로 들어가 몸을 보호하고");
    }

    static AdminQuestionRequest multipleChoice() {
        return new AdminQuestionRequest(
                QuestionType.MULTIPLE_CHOICE, "건물 밖으로 나갈 때 무엇을 이용할까요",
                List.of("엘리베이터", "계단", "창문"), List.of("계단"), "엘리베이터는 타지 않아요",
                "earthquake.md", "건물 밖으로 나갈 때에는 계단을 이용하여 신속하게 이동합니다.");
    }

    /** 보기를 일부러 섞어서 보낸다. 저장할 때 정답 순서로 바뀌어야 한다. */
    static AdminQuestionRequest ordering() {
        return new AdminQuestionRequest(
                QuestionType.ORDERING, "흔들릴 때 할 일을 순서대로 놓아 보세요",
                List.of("가스 차단", "탁자 아래로", "출구 확보"), List.of("탁자 아래로", "가스 차단", "출구 확보"),
                "몸을 먼저 지켜요",
                "earthquake.md",
                "탁자 아래로 들어가 몸을 보호하고\n흔들림이 멈추면 전기와 가스를 차단하고\n문을 열어 출구를 확보합니다");
    }

    static List<AdminQuestionRequest> fourQuestions() {
        return List.of(ox("흔들릴 때 탁자 아래로 들어가요"), ox("흔들리면 탁자 밑에서 몸을 지켜요"), multipleChoice(), ordering());
    }

    static AdminLessonCreateRequest request(Long sectionId, List<AdminQuestionRequest> questions) {
        return new AdminLessonCreateRequest(sectionId, " 엘리베이터에 있을 때 ", "엘리베이터에 있을 때", questions);
    }
}
