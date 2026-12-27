package antoniosanp.config;

import antoniosanp.exception.GlobalExceptionHandler;
import antoniosanp.security.JwtService;
import antoniosanp.web.TransactionLoggingFilter;
import feign.RequestInterceptor;
import feign.RequestTemplate;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.slf4j.MDC;
import org.springframework.http.HttpHeaders;

import java.util.Collection;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class FeignRequestInterceptorTest {

    @Mock
    private JwtService jwtService;

    @AfterEach
    void tearDown() {
        MDC.clear();
    }

    @Test
    void apply_setsBearerServiceTokenAndTransactionId() {
        FeignConfig config = new FeignConfig();
        when(jwtService.issueServiceToken("gym-crm-service")).thenReturn("svc-jwt-123");
        RequestInterceptor interceptor = config.workloadAuthAndTxInterceptor(jwtService, "gym-crm-service");

        MDC.put(GlobalExceptionHandler.MDC_TRANSACTION_ID, "tx-abc");
        RequestTemplate template = new RequestTemplate();

        interceptor.apply(template);

        Collection<String> authHeaders = template.headers().get(HttpHeaders.AUTHORIZATION);
        Collection<String> txHeaders = template.headers().get(TransactionLoggingFilter.HEADER_TRANSACTION_ID);
        assertNotNull(authHeaders);
        assertEquals("Bearer svc-jwt-123", authHeaders.iterator().next());
        assertNotNull(txHeaders);
        assertEquals("tx-abc", txHeaders.iterator().next());
    }

    @Test
    void apply_withoutMdcTransactionId_omitsTransactionHeader() {
        FeignConfig config = new FeignConfig();
        when(jwtService.issueServiceToken("gym-crm-service")).thenReturn("svc-jwt-123");
        RequestInterceptor interceptor = config.workloadAuthAndTxInterceptor(jwtService, "gym-crm-service");

        RequestTemplate template = new RequestTemplate();

        interceptor.apply(template);

        assertFalse(template.headers().containsKey(TransactionLoggingFilter.HEADER_TRANSACTION_ID));
        assertEquals("Bearer svc-jwt-123", template.headers().get(HttpHeaders.AUTHORIZATION).iterator().next());
    }
}
