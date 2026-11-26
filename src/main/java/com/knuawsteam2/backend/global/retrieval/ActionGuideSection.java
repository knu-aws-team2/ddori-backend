package com.knuawsteam2.backend.global.retrieval;

/** 행동요령 원문 한 조각. title 과 sourceUrl 은 파일 머리(front matter)에서 온다. 머리가 없으면 null 이다. */
public record ActionGuideSection(String fileName, String title, String sourceUrl, String heading, String text) {}
