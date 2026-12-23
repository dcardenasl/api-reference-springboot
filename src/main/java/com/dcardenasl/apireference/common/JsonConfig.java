package com.dcardenasl.apireference.common;

import org.springframework.boot.jackson.autoconfigure.JsonMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.MapperFeature;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.cfg.CoercionAction;
import tools.jackson.databind.cfg.CoercionInputShape;
import tools.jackson.databind.cfg.MutableCoercionConfig;
import tools.jackson.databind.module.SimpleModule;
import tools.jackson.databind.type.LogicalType;

/**
 * Strict JSON for request bodies: unknown fields are rejected, scalars are never coerced (a string is not a number,
 * a float is not an integer, a number is not a text), and names are snake_case. PATCH fields use
 * {@link com.dcardenasl.apireference.common.web.Patch} to tell an absent field from an explicit null.
 */
@Configuration(proxyBeanMethods = false)
public class JsonConfig {

    @Bean
    JsonMapperBuilderCustomizer strictJsonCustomizer() {
        return builder -> builder.enable(
                        DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES,
                        DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES,
                        DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
                .disable(
                        DeserializationFeature.ACCEPT_FLOAT_AS_INT, DeserializationFeature.ACCEPT_SINGLE_VALUE_AS_ARRAY)
                .disable(MapperFeature.ALLOW_COERCION_OF_SCALARS)
                .withCoercionConfig(LogicalType.Textual, JsonConfig::rejectScalarsForText)
                .withCoercionConfig(LogicalType.Integer, JsonConfig::rejectTextForScalars)
                .withCoercionConfig(LogicalType.Float, JsonConfig::rejectTextForScalars)
                .withCoercionConfig(LogicalType.Boolean, JsonConfig::rejectTextForScalars)
                .addModule(new SimpleModule().addDeserializer(String.class, new NulRejectingStringDeserializer()))
                .propertyNamingStrategy(PropertyNamingStrategies.SNAKE_CASE);
    }

    /** A number or boolean is not a string. */
    private static void rejectScalarsForText(MutableCoercionConfig config) {
        config.setCoercion(CoercionInputShape.Integer, CoercionAction.Fail)
                .setCoercion(CoercionInputShape.Float, CoercionAction.Fail)
                .setCoercion(CoercionInputShape.Boolean, CoercionAction.Fail);
    }

    /** A string is not a number or a boolean. */
    private static void rejectTextForScalars(MutableCoercionConfig config) {
        config.setCoercion(CoercionInputShape.String, CoercionAction.Fail);
    }
}
