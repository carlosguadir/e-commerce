package com.blossom.shop.shared.security;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;

import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class AuditLogTest {

    private final Logger logger = (Logger) LoggerFactory.getLogger(AuditLog.LOGGER_NAME);
    private final ListAppender<ILoggingEvent> appender = new ListAppender<>();

    @BeforeEach
    void attachAppender() {
        appender.start();
        logger.addAppender(appender);
    }

    @AfterEach
    void detachAppender() {
        logger.detachAppender(appender);
        MDC.clear();
    }

    @Test
    void emitsEventAndFieldsWithCorrelationIdAndRestoresMdc() {
        MDC.put(CorrelationIdFilter.MDC_KEY, "corr-123");
        MDC.put("event", "outer.event");

        AuditLog.warn("auth.login.failed", Map.of(
                "reason", "bad_password",
                "userId", "7"));

        assertThat(appender.list).hasSize(1);
        ILoggingEvent event = appender.list.get(0);
        assertThat(event.getFormattedMessage()).isEqualTo("auth.login.failed");
        assertThat(event.getMDCPropertyMap())
                .containsEntry("event", "auth.login.failed")
                .containsEntry("reason", "bad_password")
                .containsEntry("userId", "7")
                .containsEntry(CorrelationIdFilter.MDC_KEY, "corr-123");

        assertThat(MDC.get("event")).isEqualTo("outer.event");
        assertThat(MDC.get("reason")).isNull();
        assertThat(MDC.get("userId")).isNull();
        assertThat(MDC.get(CorrelationIdFilter.MDC_KEY)).isEqualTo("corr-123");
    }

    @Test
    void skipsNullFields() {
        Map<String, String> fields = new HashMap<>();
        fields.put("reason", "unknown_user");
        fields.put("userId", null);

        AuditLog.warn("auth.login.failed", fields);

        assertThat(appender.list).hasSize(1);
        assertThat(appender.list.get(0).getMDCPropertyMap())
                .containsEntry("reason", "unknown_user")
                .doesNotContainKey("userId");
    }
}
