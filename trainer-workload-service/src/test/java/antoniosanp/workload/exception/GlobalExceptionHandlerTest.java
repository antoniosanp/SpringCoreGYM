package antoniosanp.workload.exception;

import antoniosanp.workload.dto.ErrorResponse;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Path;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.core.MethodParameter;
import org.springframework.http.HttpInputMessage;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.lang.reflect.Method;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @AfterEach
    void tearDown() {
        MDC.clear();
    }

    @Test
    void handleValidation_returnsBadRequestWithFieldErrorsAndTransactionId() throws Exception {
        MDC.put(GlobalExceptionHandler.MDC_TRANSACTION_ID, "tx-val-1");
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/workloads");
        BeanPropertyBindingResult bindingResult = new BeanPropertyBindingResult(new Object(), "request");
        bindingResult.addError(new FieldError("request", "trainingDuration", "must be greater than 0"));
        Method method = GlobalExceptionHandlerTest.class.getDeclaredMethod("dummyTarget", String.class);
        MethodParameter parameter = new MethodParameter(method, 0);
        MethodArgumentNotValidException ex = new MethodArgumentNotValidException(parameter, bindingResult);

        ResponseEntity<ErrorResponse> response = handler.handleValidation(ex, request);

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals("tx-val-1", response.getBody().transactionId());
        assertEquals("must be greater than 0", response.getBody().fieldErrors().get("trainingDuration"));
        assertEquals("/api/v1/workloads", response.getBody().path());
    }

    @Test
    @SuppressWarnings("unchecked")
    void handleConstraintViolation_extractsLeafPropertyName() {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/workloads/John.Doe");
        ConstraintViolation<Object> violation = mock(ConstraintViolation.class);
        Path path = mock(Path.class);
        when(path.toString()).thenReturn("getSummary.month");
        when(violation.getPropertyPath()).thenReturn(path);
        when(violation.getMessage()).thenReturn("must be less than or equal to 12");

        ResponseEntity<ErrorResponse> response = handler.handleConstraintViolation(
                new ConstraintViolationException(Set.of(violation)), request
        );

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals("must be less than or equal to 12", response.getBody().fieldErrors().get("month"));
    }

    @Test
    void handleUnreadableBody_returnsBadRequest() {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/workloads");
        HttpMessageNotReadableException ex = new HttpMessageNotReadableException("bad json", mock(HttpInputMessage.class));

        ResponseEntity<ErrorResponse> response = handler.handleUnreadableBody(ex, request);

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals("Malformed request body or invalid field format", response.getBody().message());
        assertNull(response.getBody().fieldErrors());
    }

    @Test
    void handleTypeMismatch_returnsBadRequestWithExpectedType() {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/workloads/John.Doe");
        MethodArgumentTypeMismatchException ex = new MethodArgumentTypeMismatchException(
                "abc", Integer.class, "year", null, new NumberFormatException("abc")
        );

        ResponseEntity<ErrorResponse> response = handler.handleTypeMismatch(ex, request);

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals("Invalid format; expected Integer", response.getBody().fieldErrors().get("year"));
    }

    @Test
    void handleNotFound_returnsNotFound() {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/workloads/Missing");

        ResponseEntity<ErrorResponse> response = handler.handleNotFound(
                new ResourceNotFoundException("Trainer workload not found: Missing"), request
        );

        assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals("Trainer workload not found: Missing", response.getBody().message());
    }

    @Test
    void handleAccessDenied_returnsForbidden() {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/workloads/John.Doe");

        ResponseEntity<ErrorResponse> response = handler.handleAccessDenied(
                new AccessDeniedException("Trainers can only access their own workload summary"), request
        );

        assertEquals(HttpStatus.FORBIDDEN, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals("Trainers can only access their own workload summary", response.getBody().message());
    }

    @Test
    void handleUnexpected_returnsInternalServerError() {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/workloads");

        ResponseEntity<ErrorResponse> response = handler.handleUnexpected(
                new RuntimeException("boom"), request
        );

        assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals("An unexpected internal error occurred", response.getBody().message());
    }

    @SuppressWarnings("unused")
    private void dummyTarget(String value) {
    }
}
