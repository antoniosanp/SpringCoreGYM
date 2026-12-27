package antoniosanp.workload.web;

import antoniosanp.workload.exception.GlobalExceptionHandler;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.ContentCachingRequestWrapper;
import org.springframework.web.util.ContentCachingResponseWrapper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class TransactionLoggingFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(TransactionLoggingFilter.class);

    public static final String HEADER_TRANSACTION_ID = "X-Transaction-Id";
    private static final int MAX_CACHE_BYTES = 64 * 1024;
    private static final int MAX_LOG_BODY_LENGTH = 500;

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        String incomingTxId = request.getHeader(HEADER_TRANSACTION_ID);
        String transactionId = (incomingTxId != null && !incomingTxId.isBlank())
                ? incomingTxId.trim()
                : UUID.randomUUID().toString();

        MDC.put(GlobalExceptionHandler.MDC_TRANSACTION_ID, transactionId);
        response.setHeader(HEADER_TRANSACTION_ID, transactionId);

        ContentCachingRequestWrapper wrappedRequest = new ContentCachingRequestWrapper(request, MAX_CACHE_BYTES);
        ContentCachingResponseWrapper wrappedResponse = new ContentCachingResponseWrapper(response);

        long startNanos = System.nanoTime();
        String method = request.getMethod();
        String uri = request.getRequestURI();
        String query = request.getQueryString();

        log.info("Transaction started: method={} uri={}{}",
                method, uri, (query == null || query.isBlank()) ? "" : "?" + query);

        try {
            filterChain.doFilter(wrappedRequest, wrappedResponse);
        } finally {
            long durationMs = (System.nanoTime() - startNanos) / 1_000_000L;
            int status = wrappedResponse.getStatus();
            String requestBody = formatPayload(wrappedRequest.getContentAsByteArray());
            String responseBody = formatPayload(wrappedResponse.getContentAsByteArray());

            if (status >= 400) {
                log.warn("Transaction completed: method={} uri={} status={} durationMs={} requestBody={} responseBody={}",
                        method, uri, status, durationMs, requestBody, responseBody);
            } else {
                log.info("Transaction completed: method={} uri={} status={} durationMs={} requestBody={} responseBody={}",
                        method, uri, status, durationMs, requestBody, responseBody);
            }

            wrappedResponse.copyBodyToResponse();
            MDC.remove(GlobalExceptionHandler.MDC_TRANSACTION_ID);
        }
    }

    private String formatPayload(byte[] bytes) {
        if (bytes == null || bytes.length == 0) {
            return "<empty>";
        }
        String content = new String(bytes, StandardCharsets.UTF_8).replaceAll("\\s+", " ").trim();
        if (content.length() > MAX_LOG_BODY_LENGTH) {
            return content.substring(0, MAX_LOG_BODY_LENGTH) + "...(truncated)";
        }
        return content;
    }
}
