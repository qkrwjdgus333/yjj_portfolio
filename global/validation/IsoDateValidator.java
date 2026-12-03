package com.hkcmc.yeonjije_reservation.global.validation;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeFormatterBuilder;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.time.temporal.ChronoField;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

public class IsoDateValidator implements ConstraintValidator<IsoDate, String> {

    // 연도는 정확히 4자리. ofPattern("uuuu")는 "+20260-01-01"처럼 +가 붙은 5자리 연도도 받아서
    // 그 값이 MySQL까지 가면 DATE 범위 오류로 500이 난다
    // STRICT: 2월 30일처럼 없는 날짜를 2월 28일로 고치지 않고 오류로 본다
    public static final DateTimeFormatter FORMAT = new DateTimeFormatterBuilder()
            .appendValue(ChronoField.YEAR, 4)
            .appendLiteral('-')
            .appendValue(ChronoField.MONTH_OF_YEAR, 2)
            .appendLiteral('-')
            .appendValue(ChronoField.DAY_OF_MONTH, 2)
            .toFormatter()
            .withResolverStyle(ResolverStyle.STRICT);

    // 누락(null)은 @NotBlank가 맡는다
    @Override
    public boolean isValid(String value, ConstraintValidatorContext context) {
        boolean valid = true;
        if (value != null) {
            try {
                LocalDate.parse(value, FORMAT);
            } catch (DateTimeParseException e) {
                valid = false;
            }
        }
        return valid;
    }
}
