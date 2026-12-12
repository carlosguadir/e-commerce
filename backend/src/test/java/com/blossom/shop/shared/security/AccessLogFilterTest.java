package com.blossom.shop.shared.security;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.servlet.HandlerMapping;

import static org.assertj.core.api.Assertions.assertThat;

class AccessLogFilterTest {

    private final AccessLogFilter filter = new AccessLogFilter();
    private final Logger logger =
            (Logger) LoggerFactory.getLogger("com.blossom.shop.access");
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
    void logsOneStructuredLinePerRequestWithTemplatedPath() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/orders/42");
        request.setAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE, "/api/orders/{id}");
        request.setAttribute(AccessLogFilter.USER_ID_ATTRIBUTE, "42");
        MockHttpServletResponse response = new MockHttpServletResponse();

        FilterChain chain = (servletRequest, servletResponse) -> {
            MDC.put(CorrelationIdFilter.MDC_KEY, "corr-12345678");
            ((MockHttpServletResponse) servletResponse).setStatus(201);
        };

        filter.doFilter(request, response, chain);

        assertThat(appender.list).hasSize(1);
        ILoggingEvent event = appender.list.get(0);
        assertThat(event.getFormattedMessage()).isEqualTo("request completed");
        assertThat(event.getMDCPropertyMap())
                .containsEntry("event", "request.completed")
                .containsEntry("method", "GET")
                .containsEntry("path", "/api/orders/{id}")
                .containsEntry("status", "201")
                .containsEntry("userId", "42")
                .containsEntry(CorrelationIdFilter.MDC_KEY, "corr-12345678")
                .containsKey("durationMs");
        assertThat(event.getMDCPropertyMap().get("durationMs")).matches("\\d+");
        assertThat(MDC.get("method")).isNull();
        assertThat(MDC.get("status")).isNull();
        assertThat(MDC.get("userId")).isNull();
        assertThat(MDC.get(CorrelationIdFilter.MDC_KEY)).isEqualTo("corr-12345678");
    }

    @Test
    void fallsBackToTheRawPathAndStripsControlCharacters() {
        MockHttpServletRequest request =
                new MockHttpServletRequest("POST", "/api/products/abc\r\nnext");
        assertThat(AccessLogFilter.requestPath(request)).isEqualTo("/api/products/abcnext");
    }

    @Test
    void truncatesVeryLongPaths() {
        String path = "/api/" + "a".repeat(400);
        MockHttpServletRequest request = new MockHttpServletRequest("GET", path);
        assertThat(AccessLogFilter.requestPath(request)).hasSize(200);
    }
}
