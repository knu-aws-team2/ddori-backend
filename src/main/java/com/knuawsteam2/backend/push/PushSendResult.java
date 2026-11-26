package com.knuawsteam2.backend.push;

/** 단일 구독에 대한 Web Push 발송 결과. */
public enum PushSendResult {
    /** 푸시 서버가 정상 접수함 (HTTP 2xx) */
    SUCCESS,
    /** 만료되거나 삭제된 구독 (HTTP 404, 410). DB에서 제거한다. */
    GONE,
    /** 일시적 오류 또는 네트워크·암호화 실패. 구독은 유지하고 로그만 남긴다. */
    FAILED
}
