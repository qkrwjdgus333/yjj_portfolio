package com.hkcmc.yeonjije_reservation.global.config;

import org.springframework.boot.jackson.autoconfigure.JsonMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import tools.jackson.databind.cfg.CoercionAction;
import tools.jackson.databind.cfg.CoercionInputShape;
import tools.jackson.databind.type.LogicalType;

@Configuration
public class JacksonConfig {

    // 불리언 필드(info_public, privacy_agreed)는 JSON true/false만 받는다
    // 기본 설정은 1, "true"도 true로 바꿔 받아서, 공개·동의처럼 명시적으로 골라야 하는 값이 조용히 켜질 수 있음!
    @Bean
    JsonMapperBuilderCustomizer strictBooleanCustomizer() {
        return builder -> builder.withCoercionConfig(LogicalType.Boolean, config -> {
            config.setCoercion(CoercionInputShape.Integer, CoercionAction.Fail);
            config.setCoercion(CoercionInputShape.String, CoercionAction.Fail);
        });
    }
}
