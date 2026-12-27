package antoniosanp.workload.web;

import antoniosanp.workload.exception.GlobalExceptionHandler;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

class TransactionLoggingFilterTest {

    private final TransactionLoggingFilter filter = new TransactionLoggingFilter();

    @Test
    void doFilter_incomingTransactionId_propagatesToMdcAndResponse() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/workloads");
        request.addHeader(TransactionLoggingFilter.HEADER_TRANSACTION_ID, "tx-12345");
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicReference<String> seenTxId = new AtomicReference<>();

        FilterChain chain = (req, res) -> seenTxId.set(MDC.get(GlobalExceptionHandler.MDC_TRANSACTION_ID));

        filter.doFilter(request, response, chain);

        assertEquals("tx-12345", seenTxId.get());
        assertEquals("tx-12345", response.getHeader(TransactionLoggingFilter.HEADER_TRANSACTION_ID));
        assertNull(MDC.get(GlobalExceptionHandler.MDC_TRANSACTION_ID));
    }

    @Test
    void doFilter_missingTransactionId_generatesUuid() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/workloads/John.Doe");
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicReference<String> seenTxId = new AtomicReference<>();

        FilterChain chain = (req, res) -> seenTxId.set(MDC.get(GlobalExceptionHandler.MDC_TRANSACTION_ID));

        filter.doFilter(request, response, chain);

        assertNotNull(seenTxId.get());
        assertFalse(seenTxId.get().isBlank());
        assertEquals(seenTxId.get(), response.getHeader(TransactionLoggingFilter.HEADER_TRANSACTION_ID));
        assertNull(MDC.get(GlobalExceptionHandler.MDC_TRANSACTION_ID));
    }
}
