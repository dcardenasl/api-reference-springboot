package com.dcardenasl.apireference.common;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/** Settings read from the environment (Annex A.7). The database URL goes through spring.datasource.url. */
@ConfigurationProperties(prefix = "app")
public record AppProperties(
        @DefaultValue("") String jwtSecret,
        @DefaultValue("900") long accessTokenTtlSeconds,
        @DefaultValue("604800") long refreshTokenTtlSeconds,
        @DefaultValue("") String adminEmail,
        @DefaultValue("") String adminPassword) {}
