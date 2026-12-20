package antoniosanp.web;

import antoniosanp.exception.GlobalExceptionHandler;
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
import java.util.regex.Pattern;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class TransactionLoggingFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(TransactionLoggingFilter.class);

    public static final String HEADER_TRANSACTION_ID = "X-Transaction-Id";
    private static final int MAX_CACHE_BYTES = 64 * 1024;
    private static final int MAX_LOG_BODY_LENGTH = 500;

    private static final Pattern JSON_SECRET_PATTERN = Pattern.compile(
            "(\"(?:password|oldPassword|newPassword|token|accessToken|refreshToken)\"\\s*:\\s*\")([^\"]*)(\")",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern QUERY_SECRET_PATTERN = Pattern.compile(
            "((?:^|&)(?:password|oldPassword|newPassword)=)([^&]*)",
            Pattern.CASE_INSENSITIVE
    );

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String uri = request.getRequestURI();
        String contextPath = request.getContextPath();
        String path = (contextPath != null && !contextPath.isEmpty() && uri.startsWith(contextPath))
                ? uri.substring(contextPath.length())
                : uri;
        return path.startsWith("/actuator/prometheus");
    }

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
        String safeQuery = sanitizeQueryString(request.getQueryString());

        log.info("Transaction started: method={} uri={}{}",
                method, uri, safeQuery.isEmpty() ? "" : "?" + safeQuery);

        try {
            filterChain.doFilter(wrappedRequest, wrappedResponse);
        } finally {
            long durationMs = (System.nanoTime() - startNanos) / 1_000_000L;
            int status = wrappedResponse.getStatus();
            String safeRequestBody = sanitizePayload(extractBody(wrappedRequest.getContentAsByteArray()));
            String safeResponseBody = sanitizePayload(extractBody(wrappedResponse.getContentAsByteArray()));

            if (status >= 400) {
                log.warn("REST call completed: method={} uri={} status={} durationMs={} requestBody={} responseBody={}",
                        method, uri, status, durationMs, safeRequestBody, safeResponseBody);
            } else {
                log.info("REST call completed: method={} uri={} status={} durationMs={} requestBody={} responseBody={}",
                        method, uri, status, durationMs, safeRequestBody, safeResponseBody);
            }

            wrappedResponse.copyBodyToResponse();
            MDC.remove(GlobalExceptionHandler.MDC_TRANSACTION_ID);
        }
    }

    public static String sanitizeQueryString(String queryString) {
        if (queryString == null || queryString.isBlank()) {
            return "";
        }
        return QUERY_SECRET_PATTERN.matcher(queryString).replaceAll("$1***REDACTED***");
    }

    public static String sanitizePayload(String payload) {
        if (payload == null || payload.isBlank()) {
            return "<empty>";
        }
        String sanitized = JSON_SECRET_PATTERN.matcher(payload).replaceAll("$1***REDACTED***$3");
        sanitized = sanitized.replaceAll("\\s+", " ").trim();
        if (sanitized.length() > MAX_LOG_BODY_LENGTH) {
            return sanitized.substring(0, MAX_LOG_BODY_LENGTH) + "...(truncated)";
        }
        return sanitized;
    }

    private String extractBody(byte[] bytes) {
        if (bytes == null || bytes.length == 0) {
            return "";
        }
        return new String(bytes, StandardCharsets.UTF_8);
    }
}
