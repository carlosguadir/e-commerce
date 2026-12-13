package com.blossom.shop.shared.security;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;

import java.util.HashMap;
import java.util.Map;

/**
 * Emits security events as structured fields in the JSON logs. Fields are put
 * in MDC only for the duration of the log call, so they cannot leak into later
 * log lines. The request correlationId is already in MDC and is emitted too.
 */
public final class AuditLog {

    public static final String LOGGER_NAME = "com.blossom.shop.audit";

    private static final Logger log = LoggerFactory.getLogger(LOGGER_NAME);

    private AuditLog() {
    }

    public static void warn(String event, Map<String, String> fields) {
        Map<String, String> previous = new HashMap<>();
        previous.put("event", MDC.get("event"));
        fields.forEach((key, value) -> {
            if (value == null) {
                return;
            }
            previous.putIfAbsent(key, MDC.get(key));
            MDC.put(key, value);
        });
        MDC.put("event", event);
        try {
            log.warn(event);
        } finally {
            previous.forEach((key, value) -> {
                if (value == null) {
                    MDC.remove(key);
                } else {
                    MDC.put(key, value);
                }
            });
        }
    }
}
