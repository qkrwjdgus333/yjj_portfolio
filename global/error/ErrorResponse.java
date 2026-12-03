package com.hkcmc.yeonjije_reservation.global.error;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record ErrorResponse(int status, String code, String message, List<FieldError> fieldErrors) {

    public static ErrorResponse of(ErrorCode errorCode){
        return new ErrorResponse(errorCode.getStatus().value(),errorCode.getCode(),errorCode.getMessage(), null);
    }

    public static ErrorResponse of(ErrorCode errorCode, List<FieldError> fieldErrors){
        return new ErrorResponse(errorCode.getStatus().value(), errorCode.getCode(), errorCode.getMessage(), fieldErrors);
    }

    public record FieldError(String field, String message){// 스프링 validation의 fieldError 클래스와 헷갈리지 않게 하기 위해서 
    }

}
