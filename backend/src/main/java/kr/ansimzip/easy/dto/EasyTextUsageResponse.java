package kr.ansimzip.easy.dto;

/** 화면에 "오늘 N번 남았어요"를 띄우려고 */
public record EasyTextUsageResponse(int dailyLimit, int remainingToday) {}
