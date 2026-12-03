package com.hkcmc.yeonjije_reservation.global.error;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.context.MessageSourceResolvable;
import org.springframework.core.MethodParameter;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.validation.method.ParameterErrors;
import org.springframework.validation.method.ParameterValidationResult;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import lombok.extern.slf4j.Slf4j;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.exc.MismatchedInputException;

@Slf4j
@RestControllerAdvice // 이거 필터쪽은 못잡으니깐 혹시라도 유지보수하시는 분이 계시다면 신경써주세요!!
public class GlobalExceptionHandler {

    // 누락으로 보는 제약. 하나라도 걸리면 INVALID_INPUT, 아니면 INVALID_FORMAT
    private static final Set<String> MISSING_CONSTRAINTS = Set.of("NotBlank", "NotNull", "NotEmpty");

    // 값 타입 변환 실패 시 필드별 문구 없으면 타입으로 문구를 고른다
    private static final Map<String, String> FORMAT_MESSAGES = Map.of(
            "id", "잘못된 예약입니다.",
            "status", "올바른 상태를 선택해 주세요.",
            "page", "페이지 번호가 올바르지 않습니다.",
            "reason_code", "올바른 거절 사유를 선택해 주세요.",
            "info_public", "공개 여부 값이 올바르지 않습니다.",
            "privacy_agreed", "개인정보 수집·이용 동의 값이 올바르지 않습니다.");

    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<ErrorResponse> handleBusinessException(BusinessException e){

        ErrorCode errorCode = e.getErrorCode();
        log.warn("BusinessException: {} - {}", errorCode.getCode(), errorCode.getMessage());
        return ResponseEntity.status(errorCode.getStatus()).body(ErrorResponse.of(errorCode));
    }

    @ExceptionHandler(TooManyRequestsException.class) // 429는 Retry-After 헤더를 함께 보낸다
    public ResponseEntity<ErrorResponse> handleTooManyRequests(TooManyRequestsException e) {
        ErrorCode errorCode = e.getErrorCode();
        log.warn("BusinessException: {} - retry_after={}s", errorCode.getCode(), e.getRetryAfterSeconds());
        return ResponseEntity.status(errorCode.getStatus())
                .header(HttpHeaders.RETRY_AFTER, String.valueOf(e.getRetryAfterSeconds()))
                .body(ErrorResponse.of(errorCode));
    }

    @ExceptionHandler(AlreadyProcessedException.class) // 409 ALREADY_PROCESSED는 현재 상태까지 담는다
    public ResponseEntity<AlreadyProcessedResponse> handleAlreadyProcessed(AlreadyProcessedException e) {
        log.warn("BusinessException: {} - current_status={}", e.getErrorCode().getCode(), e.getCurrentStatus());
        return ResponseEntity.status(e.getErrorCode().getStatus()).body(AlreadyProcessedResponse.of(e));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class) //@Valid @RequestBody 검증실패시
    public ResponseEntity<ErrorResponse> handleMethodArgumentNotValid(MethodArgumentNotValidException e) {
        List<Violation> violations = e.getBindingResult().getFieldErrors().stream()
                .map(GlobalExceptionHandler::toViolation)
                .toList();

        return fieldErrorResponse(violations);
    }

    @ExceptionHandler(HandlerMethodValidationException.class) // @RequestParam, @PathVariable 등에 직접 붙인 제약 검증 실패
    public ResponseEntity<ErrorResponse> handleHandlerMethodValidation(HandlerMethodValidationException e) {
        List<Violation> violations = new ArrayList<>();
        for (ParameterValidationResult result : e.getParameterValidationResults()) {
            if (result instanceof ParameterErrors errors) { // 같은 메서드의 @Valid 객체도 여기로 묶여 온다 → 필드 단위로
                errors.getFieldErrors().forEach(error -> violations.add(toViolation(error)));
            } else {
                String field = parameterName(result.getMethodParameter());
                result.getResolvableErrors().forEach(error -> violations.add(
                        new Violation(field, constraintOf(error), error.getDefaultMessage())));
            }
        }

        return fieldErrorResponse(violations);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class) // Body 없음, JSON 문법 오류, 값 타입 불일치
    public ResponseEntity<ErrorResponse> handleHttpMessageNotReadable(HttpMessageNotReadableException e){
        ErrorCode errorCode = ErrorCode.INVALID_FORMAT;
        // 필드를 알 수 없는 케이스(Body 없음, 문법 오류)는 field_errors 없이 응답
        ErrorResponse body = ErrorResponse.of(errorCode);

        // 값의 타입이 안맞아 실패한 케이스는 어느 필드인지 알려준다
        if(e.getCause() instanceof MismatchedInputException cause && !cause.getPath().isEmpty()){
            String field = jsonPath(cause.getPath());
            ErrorResponse.FieldError fieldError = new ErrorResponse.FieldError(field, formatMessage(field, cause.getTargetType()));
            body = ErrorResponse.of(errorCode, List.of(fieldError));
        }

        return ResponseEntity.status(errorCode.getStatus()).body(body);
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class) // 쿼리, 경로, 헤더 값 타입 변환 실패
    public ResponseEntity<ErrorResponse> handleMethodArgumentTypeMismatch(MethodArgumentTypeMismatchException e){
        ErrorResponse body;
        if (e.getParameter().hasParameterAnnotation(RequestHeader.class)) { // 받는 헤더는 Idempotency-Key(UUID) 하나뿐
            body = ErrorResponse.of(ErrorCode.INVALID_IDEMPOTENCY_KEY);
        } else {
            String field = e.getName();
            ErrorResponse.FieldError fieldError = new ErrorResponse.FieldError(field, formatMessage(field, e.getRequiredType()));
            body = ErrorResponse.of(ErrorCode.INVALID_FORMAT, List.of(fieldError));
        }

        return ResponseEntity.status(body.status()).body(body);
    }

    @ExceptionHandler(MissingServletRequestParameterException.class) // 필수 쿼리 파라미터 누락
    public ResponseEntity<ErrorResponse> handleMissingServletRequestParameter(MissingServletRequestParameterException e) {
        ErrorCode errorCode = ErrorCode.INVALID_INPUT;
        String paramName = e.getParameterName();
        ErrorResponse.FieldError fieldError = new ErrorResponse.FieldError(paramName, missingParamMessage(paramName));

        return ResponseEntity.status(errorCode.getStatus()).body(ErrorResponse.of(errorCode, List.of(fieldError)));
    }

    @ExceptionHandler(MissingRequestHeaderException.class) // 필수 헤더 누락 (빈 값 포함)
    public ResponseEntity<ErrorResponse> handleMissingRequestHeader(MissingRequestHeaderException e) {
        ErrorCode errorCode = ErrorCode.INVALID_IDEMPOTENCY_KEY;

        return ResponseEntity.status(errorCode.getStatus()).body(ErrorResponse.of(errorCode));
    }

    @ExceptionHandler(PessimisticLockingFailureException.class) // 잠금 대기 시간 초과, 교착 상태
    public ResponseEntity<ErrorResponse> handlePessimisticLockingFailure(PessimisticLockingFailureException e) {
        ErrorCode errorCode = ErrorCode.CONCURRENT_REQUEST;
        log.warn("Lock failure: {}", e.getClass().getSimpleName());

        return ResponseEntity.status(errorCode.getStatus()).body(ErrorResponse.of(errorCode));
    }

    @ExceptionHandler(Exception.class) // 위에서 처리하지 않은 나머지 전부
    public ResponseEntity<ErrorResponse> handleException(Exception e) {
        ResponseEntity<ErrorResponse> response;
        // 없는 URL(404), 메서드 틀림(405), JSON 아님(415) 같은 Spring MVC 4xx는 상태를 유지하고 본문만 우리 형식으로
        if (e instanceof org.springframework.web.ErrorResponse springError
                && springError.getStatusCode().is4xxClientError()) {
            HttpStatusCode statusCode = springError.getStatusCode();
            HttpStatus status = HttpStatus.resolve(statusCode.value());
            String code = (status != null) ? status.name() : "CLIENT_ERROR";
            // 메시지에 요청 주소가 풀린 채로 들어간다(없는 URL 404 등). 줄바꿈으로 가짜 로그 줄을 만들지 못하게 정리
            log.warn("Spring MVC exception: {} - {}", statusCode.value(), LogText.clean(e.getMessage()));

            response = ResponseEntity.status(statusCode)
                    .body(new ErrorResponse(statusCode.value(), code, "요청을 처리할 수 없습니다.", null));
        } else {
            // 예상치 못한 에러를 위해 스택트레이스 남기기!
            log.error("Unhandled exception", e);
            ErrorCode errorCode = ErrorCode.INTERNAL_ERROR;

            response = ResponseEntity.status(errorCode.getStatus()).body(ErrorResponse.of(errorCode));
        }

        return response;
    }

    // 필드 하나에 제약 위반 하나. constraint는 NotBlank, Size 같은 제약 이름
    private record Violation(String field, String constraint, String message) {

        boolean isMissing() {
            return MISSING_CONSTRAINTS.contains(constraint);
        }
    }

    private static Violation toViolation(FieldError error) {
        return new Violation(toSnakeCase(error.getField()), error.getCode(), error.getDefaultMessage());
    }

    // 400 응답 조립: 필드마다 문구 하나만 (누락 문구 우선), 누락이 하나라도 있으면 INVALID_INPUT
    private static ResponseEntity<ErrorResponse> fieldErrorResponse(List<Violation> violations) {
        Map<String, Violation> byField = new LinkedHashMap<>();
        for (Violation violation : violations) {
            byField.merge(violation.field(), violation,
                    (kept, added) -> (added.isMissing() && !kept.isMissing()) ? added : kept);
        }

        ErrorCode errorCode = byField.values().stream().anyMatch(Violation::isMissing)
                ? ErrorCode.INVALID_INPUT
                : ErrorCode.INVALID_FORMAT;

        List<ErrorResponse.FieldError> fieldErrors = byField.values().stream()
                .map(violation -> new ErrorResponse.FieldError(violation.field(), violation.message()))
                .toList();

        return ResponseEntity
                .status(errorCode.getStatus())
                .body(ErrorResponse.of(errorCode, fieldErrors));
    }

    // 메서드 검증 오류의 codes는 "Min.controller#method.page", ..., "Min" 순서라 마지막이 제약 이름
    private static String constraintOf(MessageSourceResolvable error) {
        String[] codes = error.getCodes();
        String constraint = null;
        if (codes != null && codes.length > 0) {
            constraint = codes[codes.length - 1];
        }
        return constraint;
    }

    // @RequestParam("name")처럼 이름을 따로 줬으면 그 이름, 아니면 자바 파라미터 이름
    private static String parameterName(MethodParameter parameter) {
        String name = parameter.getParameterName();
        RequestParam requestParam = parameter.getParameterAnnotation(RequestParam.class);
        PathVariable pathVariable = parameter.getParameterAnnotation(PathVariable.class);
        if (requestParam != null) {
            name = firstNonEmpty(requestParam.name(), requestParam.value(), name);
        } else if (pathVariable != null) {
            name = firstNonEmpty(pathVariable.name(), pathVariable.value(), name);
        }
        return name;
    }

    private static String firstNonEmpty(String first, String second, String fallback) {
        String result = fallback;
        if (!first.isEmpty()) {
            result = first;
        } else if (!second.isEmpty()) {
            result = second;
        }
        return result;
    }

    // Jackson 경로 → "slots[1]", "applicant.name" 같은 필드 이름 (JSON 이름이라 이미 snake_case)
    private static String jsonPath(List<JacksonException.Reference> path) {
        StringBuilder field = new StringBuilder();
        for (JacksonException.Reference reference : path) {
            if (reference.getPropertyName() != null) {
                if (!field.isEmpty()) {
                    field.append('.');
                }
                field.append(reference.getPropertyName());
            } else if (reference.getIndex() >= 0) {
                field.append('[').append(reference.getIndex()).append(']');
            }
        }
        return field.toString();
    }

    private static String toSnakeCase(String fieldName){//스네이크케이스로 바꾸는 method
        return fieldName.replaceAll("([A-Z])", "_$1").toLowerCase();
    }

    private static String formatMessage(String field, Class<?> targetType) {
        String message = FORMAT_MESSAGES.get(field);
        if (message == null) {
            message = parseErrorMessage(targetType);
        }
        return message;
    }

    private static String parseErrorMessage(Class<?> targetType){// 파싱 이쁘게 하려고
        String message = "형식이 올바르지 않습니다.";
        if (targetType == LocalDateTime.class) {
            message = "날짜는 yyyy-MM-ddTHH:mm:ss 형식으로 입력해 주세요.";
        } else if (targetType == LocalDate.class) {
            message = "날짜는 yyyy-MM-dd 형식으로 입력해 주세요.";
        } else if (targetType == YearMonth.class) {
            message = "달은 yyyy-MM 형식으로 입력해 주세요.";
        }
        return message;
    }

    // 필수 쿼리 파라미터 누락 시 field_errors 문구
    private static String missingParamMessage(String paramName) {
        return switch (paramName) {
            case "month" -> "조회할 달을 입력해 주세요.";
            case "date" -> "조회할 날짜를 입력해 주세요.";
            default -> "필수 값을 입력해 주세요.";
        };
    }
}
