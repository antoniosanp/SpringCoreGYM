package antoniosanp.validation;

import antoniosanp.domain.Trainee;
import antoniosanp.domain.Trainer;
import antoniosanp.domain.Training;
import antoniosanp.domain.TrainingType;
import antoniosanp.domain.User;
import antoniosanp.exception.ValidationException;
import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

class EntityValidatorTest {

    private static ValidatorFactory validatorFactory;
    private EntityValidator entityValidator;

    @BeforeAll
    static void initFactory() {
        validatorFactory = Validation.buildDefaultValidatorFactory();
    }

    @AfterAll
    static void closeFactory() {
        if (validatorFactory != null) {
            validatorFactory.close();
        }
    }

    @BeforeEach
    void setUp() {
        entityValidator = new EntityValidator();
        entityValidator.setValidator(validatorFactory.getValidator());
    }

    @Test
    void validate_shouldPassForValidTrainee() {
        User user = new User(1L, "John", "Smith", "John.Smith", "pass123456", true);
        Trainee trainee = new Trainee(1L, LocalDate.of(1998, 5, 15), "123 Main St", user);

        assertDoesNotThrow(() -> entityValidator.validate(trainee));
    }

    @Test
    void validate_shouldThrowWhenObjectIsNull() {
        assertThrows(ValidationException.class, () -> entityValidator.validate(null));
    }

    @Test
    void validate_shouldCascadeValidationToNestedUser() {
        User invalidUser = new User(1L, " ", "Smith", "John.Smith", "pass123456", null);
        Trainee trainee = new Trainee(1L, null, null, invalidUser);

        ValidationException ex = assertThrows(ValidationException.class, () -> entityValidator.validate(trainee));
        assertTrue(ex.getMessage().contains("user.firstName"));
        assertTrue(ex.getMessage().contains("user.isActive"));
    }

    @Test
    void validate_shouldRejectTrainingWithNonPositiveDurationOrBlankName() {
        User u1 = new User(1L, "John", "Smith", "John.Smith", "pass123456", true);
        User u2 = new User(2L, "Mike", "Brown", "Mike.Brown", "pass654321", true);
        TrainingType fitness = new TrainingType(1L, "FITNESS");
        Trainee trainee = new Trainee(1L, null, null, u1);
        Trainer trainer = new Trainer(1L, fitness, u2);

        Training invalidTraining = new Training(null, trainee, trainer, " ", fitness, LocalDate.now(), 0);

        ValidationException ex = assertThrows(ValidationException.class, () -> entityValidator.validate(invalidTraining));
        assertTrue(ex.getMessage().contains("trainingName"));
        assertTrue(ex.getMessage().contains("trainingDuration"));
    }
}
