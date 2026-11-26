package com.knuawsteam2.backend.alert;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import software.amazon.awssdk.awscore.exception.AwsServiceException;
import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.services.polly.PollyClient;
import software.amazon.awssdk.services.polly.model.OutputFormat;
import software.amazon.awssdk.services.polly.model.SynthesizeSpeechRequest;
import software.amazon.awssdk.services.polly.model.TextType;

/** Amazon Polly로 문장을 MP3로 합성한다. */
public class PollyVoiceSynthesizer implements VoiceSynthesizer {

    private static final Logger log = LoggerFactory.getLogger(PollyVoiceSynthesizer.class);

    private final PollyClient pollyClient;
    private final String voiceId;
    private final String engine;

    public PollyVoiceSynthesizer(PollyClient pollyClient, String voiceId, String engine) {
        this.pollyClient = pollyClient;
        this.voiceId = voiceId;
        this.engine = engine;
    }

    @Override
    public byte[] synthesize(String text) {
        SynthesizeSpeechRequest request = SynthesizeSpeechRequest.builder()
                .voiceId(voiceId)
                .engine(engine)
                .outputFormat(OutputFormat.MP3)
                .textType(TextType.TEXT)
                .text(text)
                .build();
        try {
            return pollyClient.synthesizeSpeechAsBytes(request).asByteArray();
        } catch (SdkException e) {
            // 재난 문장은 로그에 남기지 않는다. 오류 코드와 상태만 남긴다.
            if (e instanceof AwsServiceException ase && ase.awsErrorDetails() != null) {
                log.warn("Polly 음성 합성에 실패했다. errorCode={}, status={}",
                        ase.awsErrorDetails().errorCode(), ase.statusCode());
            } else {
                log.warn("Polly 음성 합성에 실패했다. type={}", e.getClass().getSimpleName());
            }
            throw new VoiceSynthesisFailedException(e);
        }
    }

    @Override
    public String cacheKeyPrefix() {
        return "polly:" + voiceId + ":" + engine;
    }
}
