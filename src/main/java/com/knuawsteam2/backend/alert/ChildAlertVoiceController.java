package com.knuawsteam2.backend.alert;

import com.knuawsteam2.backend.global.security.JwtSubjects;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "아이 재난 알림", description = "아이 토큰으로 쓰는 재난 알림 API")
@RestController
@RequestMapping("/api/children/me/alerts")
@RequiredArgsConstructor
public class ChildAlertVoiceController {

    private static final MediaType AUDIO_MPEG = MediaType.parseMediaType("audio/mpeg");

    private final AlertVoiceService alertVoiceService;

    // produces 를 걸지 않는다. 걸면 Accept: audio/mpeg 로 부른 요청의 에러 JSON 이 406 이 된다.
    @Operation(
            summary = "재난 알림 안내 문장 음성",
            description = """
                    알림 한 건의 안내 문장을 읽는 MP3 음성을 돌려준다. 아이 토큰이 필요하다.
                    읽는 문장은 알림 화면의 easyMessage 와 같다. 변환이 끝났으면 쉬운 말, 아직이거나 실패했으면 재난 종류별 기본 문장이다.
                    <audio src> 에는 Authorization 헤더가 붙지 않는다. API 클라이언트로 받아서 blob 으로 재생한다.
                    없는 알림, 내 지역이 아닌 알림, 7일이 지난 알림, 아이 등록 이전에 발송된 알림, 지역이 없는 아이는 404(ALERT_NOT_FOUND)이다.
                    토큰이 없거나 토큰의 아이가 없으면 401(UNAUTHORIZED), 보호자 토큰이면 403(FORBIDDEN)이다.
                    음성을 만들지 못하면 502(VOICE_SYNTHESIS_FAILED), 음성 기능이 꺼져 있으면 503(VOICE_UNAVAILABLE)이다.
                    502, 503 이면 브라우저 음성으로 읽는다.""")
    @ApiResponse(
            responseCode = "200",
            description = "MP3 음성",
            content = @Content(mediaType = "audio/mpeg", schema = @Schema(type = "string", format = "binary")))
    @GetMapping("/{alertId}/voice")
    public ResponseEntity<byte[]> voice(@AuthenticationPrincipal Jwt jwt, @PathVariable Long alertId) {
        byte[] audio = alertVoiceService.getVoice(JwtSubjects.userId(jwt), alertId);
        return ResponseEntity.ok()
                .contentType(AUDIO_MPEG)
                .cacheControl(CacheControl.noStore())
                .body(audio);
    }
}
