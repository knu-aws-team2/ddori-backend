package com.knuawsteam2.backend.alert;

/**
 * 재난문자 원문을 쉬운 말로 바꾸는 변환기. 실패하면 {@link EasyMessageConversionException} 을 던진다.
 */
public interface EasyMessageConverter {

    EasyMessage convert(DisasterMessage message);

    /** 어떤 변환기가 만들었는지 남기는 이름 (converted_by 값). */
    String name();
}
