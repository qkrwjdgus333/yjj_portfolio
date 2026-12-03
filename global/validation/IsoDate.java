package com.hkcmc.yeonjije_reservation.global.validation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

// yyyy-MM-dd 문자열이면서 실제 있는 날짜인지 (2026-02-30, 2026-13-01은 형식 오류)
// LocalDate로 바로 받으면 JSON 변환이 첫 오류에서 멈춰 field_errors를 다 못 모으기 때문에 문자열로 받고 이걸로 검사한다
@Target({ElementType.FIELD, ElementType.PARAMETER, ElementType.TYPE_USE})
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = IsoDateValidator.class)
public @interface IsoDate {

    String message() default "날짜는 yyyy-MM-dd 형식으로 입력해 주세요.";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
