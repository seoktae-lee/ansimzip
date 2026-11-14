package kr.ansimzip.easy.dto;

/**
 * @param remainingToday 오늘(한국 시간) 이 사람이 더 쓸 수 있는 횟수
 */
public record EasyTextResponse(EasyTextMode mode, String result, int remainingToday) {}
