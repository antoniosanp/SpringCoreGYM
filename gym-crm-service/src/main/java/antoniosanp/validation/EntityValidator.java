package antoniosanp.validation;

import antoniosanp.exception.ValidationException;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.Set;
import java.util.stream.Collectors;

@Component
public class EntityValidator {

    private static final Logger log = LoggerFactory.getLogger(EntityValidator.class);

    private Validator validator;

    @Autowired
    public void setValidator(Validator validator) {
        this.validator = validator;
    }

    public <T> void validate(T object) {
        if (object == null) {
            log.warn("Validation failed: target object is null");
            throw new ValidationException("Object to validate cannot be null");
        }

        Set<ConstraintViolation<T>> violations = validator.validate(object);
        if (!violations.isEmpty()) {
            String message = violations.stream()
                    .map(v -> v.getPropertyPath() + ": " + v.getMessage())
                    .sorted()
                    .collect(Collectors.joining("; "));
            log.warn("Validation failed for {}: {}", object.getClass().getSimpleName(), message);
            throw new ValidationException("Validation failed: " + message);
        }
    }
}
