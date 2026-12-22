package com.dcardenasl.apireference.common;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Turns on {@code @Scheduled}, used by the export worker. */
@Configuration(proxyBeanMethods = false)
@EnableScheduling
public class SchedulingConfig {}
