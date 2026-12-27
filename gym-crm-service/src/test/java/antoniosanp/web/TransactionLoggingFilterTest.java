package antoniosanp.web;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import antoniosanp.exception.GlobalExceptionHandler;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

class TransactionLoggingFilterTest {

    @Test
    void sanitizeHelpers_shouldRedactPasswordsInQueryAndJson() {
        String safeQuery = TransactionLoggingFilter.sanitizeQueryString("username=John.Smith&password=TopSecret123&other=1");
        assertTrue(safeQuery.contains("username=John.Smith"));
        assertTrue(safeQuery.contains("password=***REDACTED***"));
        assertFalse(safeQuery.contains("TopSecret123"));

        String safeJson = TransactionLoggingFilter.sanitizePayload(
                "{\"username\":\"John.Smith\",\"oldPassword\":\"Old123\",\"newPassword\":\"New456\","
                        + "\"token\":\"jwt-tok-1\",\"accessToken\":\"jwt-acc-2\",\"refreshToken\":\"jwt-ref-3\"}"
        );
        assertTrue(safeJson.contains("\"oldPassword\":\"***REDACTED***\""));
        assertTrue(safeJson.contains("\"newPassword\":\"***REDACTED***\""));
        assertTrue(safeJson.contains("\"token\":\"***REDACTED***\""));
        assertTrue(safeJson.contains("\"accessToken\":\"***REDACTED***\""));
        assertTrue(safeJson.contains("\"refreshToken\":\"***REDACTED***\""));
        assertFalse(safeJson.contains("Old123"));
        assertFalse(safeJson.contains("New456"));
        assertFalse(safeJson.contains("jwt-tok-1"));
        assertFalse(safeJson.contains("jwt-acc-2"));
        assertFalse(safeJson.contains("jwt-ref-3"));
    }

    @Test
    void filter_shouldGenerateAndPropagateTransactionIdAndMaskLoggedSecrets() throws Exception {
        Logger logger = (Logger) LoggerFactory.getLogger(TransactionLoggingFilter.class);
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);

        try {
            TransactionLoggingFilter filter = new TransactionLoggingFilter();

            MockHttpServletRequest request = new MockHttpServletRequest("PUT", "/api/v1/auth/login");
            request.setQueryString("username=John.Smith&password=QuerySecret");
            request.setContent("{\"username\":\"John.Smith\",\"oldPassword\":\"OldSecret\",\"newPassword\":\"NewSecret\"}"
                    .getBytes(StandardCharsets.UTF_8));
            MockHttpServletResponse response = new MockHttpServletResponse();

            FilterChain chain = (req, res) -> {
                assertNotNull(MDC.get(GlobalExceptionHandler.MDC_TRANSACTION_ID));
                req.getInputStream().readAllBytes();
                res.getWriter().write("{\"status\":\"ok\"}");
            };

            filter.doFilter(request, response, chain);

            String txId = response.getHeader(TransactionLoggingFilter.HEADER_TRANSACTION_ID);
            assertNotNull(txId);
            assertFalse(txId.isBlank());
            assertNull(MDC.get(GlobalExceptionHandler.MDC_TRANSACTION_ID));

            String allLogs = appender.list.stream()
                    .map(ILoggingEvent::getFormattedMessage)
                    .reduce("", (a, b) -> a + "\n" + b);
            assertFalse(allLogs.contains("QuerySecret"));
            assertFalse(allLogs.contains("OldSecret"));
            assertFalse(allLogs.contains("NewSecret"));
            assertTrue(allLogs.contains("***REDACTED***"));

            MockHttpServletRequest propagatedReq = new MockHttpServletRequest("GET", "/api/v1/training-types");
            propagatedReq.addHeader(TransactionLoggingFilter.HEADER_TRANSACTION_ID, "custom-tx-999");
            MockHttpServletResponse propagatedRes = new MockHttpServletResponse();
            filter.doFilter(propagatedReq, propagatedRes, (req, res) ->
                    assertEquals("custom-tx-999", MDC.get(GlobalExceptionHandler.MDC_TRANSACTION_ID)));
            assertEquals("custom-tx-999", propagatedRes.getHeader(TransactionLoggingFilter.HEADER_TRANSACTION_ID));

            MockHttpServletRequest promReq = new MockHttpServletRequest("GET", "/actuator/prometheus");
            MockHttpServletResponse promRes = new MockHttpServletResponse();
            filter.doFilter(promReq, promRes, (req, res) ->
                    assertNull(MDC.get(GlobalExceptionHandler.MDC_TRANSACTION_ID)));
            assertNull(promRes.getHeader(TransactionLoggingFilter.HEADER_TRANSACTION_ID));
        } finally {
            logger.detachAppender(appender);
        }
    }
}
