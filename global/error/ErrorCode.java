package com.hkcmc.yeonjije_reservation.global.error;

import org.springframework.http.HttpStatus;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum ErrorCode {

    // 400
    INVALID_INPUT(HttpStatus.BAD_REQUEST, "INVALID_INPUT", "입력값을 확인해 주세요."),
    INVALID_FORMAT(HttpStatus.BAD_REQUEST, "INVALID_FORMAT", "입력값을 확인해 주세요."),
    INVALID_IDEMPOTENCY_KEY(HttpStatus.BAD_REQUEST, "INVALID_IDEMPOTENCY_KEY", "잘못된 요청입니다. 화면을 새로고침한 뒤 다시 시도해 주세요."),

    // 401
    UNAUTHORIZED(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "로그인이 필요합니다."),
    LOGIN_FAILED(HttpStatus.UNAUTHORIZED, "LOGIN_FAILED", "아이디 또는 비밀번호를 확인해 주세요."),

    // 403
    ADMIN_IP_NOT_ALLOWED(HttpStatus.FORBIDDEN, "ADMIN_IP_NOT_ALLOWED", "회사 안에서만 접속할 수 있습니다."), // app.admin.allowed-ips
    ADMIN_ORIGIN_NOT_ALLOWED(HttpStatus.FORBIDDEN, "ADMIN_ORIGIN_NOT_ALLOWED", "허용되지 않은 요청입니다. 관리자 화면에서 다시 시도해 주세요."), // AdminOriginInterceptor

    // 404
    RESERVATION_NOT_FOUND(HttpStatus.NOT_FOUND, "RESERVATION_NOT_FOUND", "예약 번호가 일치하지 않습니다. 다시 입력해 주세요."),
    RESERVATION_NOT_FOUND_FOR_ADMIN(HttpStatus.NOT_FOUND, "RESERVATION_NOT_FOUND", "예약을 찾을 수 없습니다."),
    SLOT_RESERVATION_NOT_FOUND(HttpStatus.NOT_FOUND, "SLOT_RESERVATION_NOT_FOUND", "예약 정보를 찾을 수 없습니다. 화면을 새로고침해 주세요."),

    // 409
    TIME_SLOT_CONFLICT(HttpStatus.CONFLICT, "TIME_SLOT_CONFLICT", "선택한 시간에 이미 확정된 예약이 있습니다. 다른 시간을 선택해 주세요."),
    APPROVE_TIME_SLOT_CONFLICT(HttpStatus.CONFLICT, "TIME_SLOT_CONFLICT", "이미 승인된 예약과 시간이 겹쳐 승인할 수 없습니다."),
    ALREADY_PROCESSED(HttpStatus.CONFLICT, "ALREADY_PROCESSED", "이미 처리된 예약입니다."),
    RESERVATION_EXPIRED(HttpStatus.CONFLICT, "RESERVATION_EXPIRED", "이용 시간이 끝난 예약은 승인할 수 없습니다."),
    REJECT_RESERVATION_ENDED(HttpStatus.CONFLICT, "RESERVATION_EXPIRED", "이용 시간이 끝난 예약은 거절할 수 없습니다."),
    ALREADY_CANCELED(HttpStatus.CONFLICT, "NOT_CANCELABLE", "이미 취소된 예약입니다."),
    REJECTED_NOT_CANCELABLE(HttpStatus.CONFLICT, "NOT_CANCELABLE", "거절된 예약은 취소할 수 없습니다."),
    ENDED_NOT_CANCELABLE(HttpStatus.CONFLICT, "NOT_CANCELABLE", "이용 시간이 끝난 예약은 취소할 수 없습니다."),
    CONCURRENT_REQUEST(HttpStatus.CONFLICT, "CONCURRENT_REQUEST", "다른 요청을 처리하고 있습니다. 잠시 후 다시 시도해 주세요."),

    // 413 (RequestSizeLimitFilter가 컨트롤러 전에 바로 응답한다)
    REQUEST_TOO_LARGE(HttpStatus.CONTENT_TOO_LARGE, "REQUEST_TOO_LARGE", "요청이 너무 큽니다."),

    // 422 업무 규칙 위반
    PRIVACY_NOT_AGREED(HttpStatus.UNPROCESSABLE_CONTENT, "PRIVACY_NOT_AGREED", "개인정보 수집·이용에 동의해 주세요."),
    INVALID_SLOT(HttpStatus.UNPROCESSABLE_CONTENT, "INVALID_SLOT", "선택할 수 없는 시간이 포함되어 있습니다."),
    PAST_TIME(HttpStatus.UNPROCESSABLE_CONTENT, "PAST_TIME", "지난 시간은 예약할 수 없습니다."),
    RESERVATION_TOO_FAR(HttpStatus.UNPROCESSABLE_CONTENT, "RESERVATION_TOO_FAR", "예약은 오늘부터 3개월 이내 날짜만 가능합니다."), // ReservableDatePolicy.MAX_MONTHS_AHEAD
    NOT_RESERVABLE_DATE(HttpStatus.UNPROCESSABLE_CONTENT, "NOT_RESERVABLE_DATE", "주말과 공휴일에는 예약할 수 없습니다."),
    INVALID_EMAIL_DOMAIN(HttpStatus.UNPROCESSABLE_CONTENT, "INVALID_EMAIL_DOMAIN", "메일을 받을 수 있는 이메일 주소인지 확인해 주세요."), // app.email-domain-check

    // 429
    TOO_MANY_REQUESTS(HttpStatus.TOO_MANY_REQUESTS, "TOO_MANY_REQUESTS", "요청이 많습니다. 잠시 후 다시 시도해 주세요."),
    APPLY_TOO_FAST(HttpStatus.TOO_MANY_REQUESTS, "APPLY_TOO_FAST", "신청을 너무 빠르게 연달아 보냈습니다. 잠시 후 다시 신청해 주세요."), // app.rate-limit.apply-burst-*
    APPLY_DAILY_LIMIT(HttpStatus.TOO_MANY_REQUESTS, "APPLY_DAILY_LIMIT", "하루에 신청할 수 있는 횟수를 넘었습니다. 내일 다시 신청해 주세요."), // app.rate-limit.apply-daily-*
    LOGIN_LOCKED(HttpStatus.TOO_MANY_REQUESTS, "LOGIN_LOCKED", "로그인 시도가 너무 많습니다. 10분 후 다시 시도해 주세요."),

    // 500
    INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "INTERNAL_ERROR", "일시적인 오류가 발생했습니다. 잠시 후 다시 시도해 주세요.");

    private final HttpStatus status;
    private final String code;
    private final String message;

}
