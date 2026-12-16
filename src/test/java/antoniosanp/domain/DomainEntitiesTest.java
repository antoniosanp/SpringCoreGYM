package antoniosanp.domain;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class DomainEntitiesTest {

    @Test
    void user_shouldImplementEqualityHashCodeAndNeverLeakPasswordInToString() {
        User u1 = new User(1L, "John", "Smith", "John.Smith", "TopSecret99", true);
        User u1Copy = new User(1L, "John", "Smith", "John.Smith", "OtherPass00", true);
        User u2 = new User(2L, "Jane", "Doe", "Jane.Doe", "Pass123456", true);
        User transientUser = new User(null, "New", "User", "New.User", "Pass123456", true);

        assertEquals(u1, u1);
        assertEquals(u1, u1Copy);
        assertNotEquals(u1, u2);
        assertNotEquals(u1, transientUser);
        assertNotEquals(u1, "notAUser");
        assertEquals(u1.hashCode(), u2.hashCode());

        String str = u1.toString();
        assertTrue(str.contains("John.Smith"));
        assertFalse(str.contains("TopSecret99"));
    }

    @Test
    void trainingType_shouldImplementEqualityAndToString() {
        TrainingType t1 = new TrainingType(1L, "FITNESS");
        TrainingType t1Copy = new TrainingType(1L, "FITNESS");
        TrainingType t2 = new TrainingType(2L, "YOGA");
        TrainingType empty = new TrainingType();

        assertEquals(t1, t1);
        assertEquals(t1, t1Copy);
        assertNotEquals(t1, t2);
        assertNotEquals(t1, empty);
        assertNotEquals(t1, "FITNESS");
        assertEquals(t1.hashCode(), t2.hashCode());
        assertTrue(t1.toString().contains("FITNESS"));
    }

    @Test
    void traineeTrainerAndTraining_shouldImplementEqualityToStringAndNullSafeCollections() {
        User u1 = new User(1L, "John", "Smith", "John.Smith", "pass123456", true);
        User u2 = new User(2L, "Mike", "Brown", "Mike.Brown", "pass654321", true);
        TrainingType fitness = new TrainingType(1L, "FITNESS");

        Trainee trainee1 = new Trainee(1L, LocalDate.of(1998, 5, 15), "123 Main St", u1);
        Trainee trainee1Copy = new Trainee(1L, null, null, u1);
        Trainee trainee2 = new Trainee(2L, null, null, u1);

        trainee1.setTrainers(null);
        trainee1.setTrainings(null);
        assertNotNull(trainee1.getTrainers());
        assertNotNull(trainee1.getTrainings());

        assertEquals(trainee1, trainee1);
        assertEquals(trainee1, trainee1Copy);
        assertNotEquals(trainee1, trainee2);
        assertNotEquals(trainee1, "other");
        assertEquals(trainee1.hashCode(), trainee2.hashCode());
        assertTrue(trainee1.toString().contains("John.Smith"));

        Trainer trainer1 = new Trainer(1L, fitness, u2);
        Trainer trainer1Copy = new Trainer(1L, fitness, u2);
        Trainer trainer2 = new Trainer(2L, fitness, u2);

        trainer1.setTrainees(null);
        trainer1.setTrainings(null);
        assertNotNull(trainer1.getTrainees());
        assertNotNull(trainer1.getTrainings());

        trainer1.setTrainees(Set.of(trainee1));
        assertEquals(1, trainer1.getTrainees().size());
        assertEquals(trainer1, trainer1);
        assertEquals(trainer1, trainer1Copy);
        assertNotEquals(trainer1, trainer2);
        assertNotEquals(trainer1, "other");
        assertEquals(trainer1.hashCode(), trainer2.hashCode());
        assertTrue(trainer1.toString().contains("Mike.Brown"));

        Training tr1 = new Training(10L, trainee1, trainer1, "Cardio", fitness, LocalDate.of(2026, 3, 1), 45);
        Training tr1Copy = new Training(10L, trainee1, trainer1, "Cardio", fitness, LocalDate.of(2026, 3, 1), 45);
        Training tr2 = new Training(11L, trainee1, trainer1, "Yoga", fitness, LocalDate.of(2026, 3, 2), 60);

        trainee1.setTrainings(List.of(tr1));
        trainer1.setTrainings(List.of(tr1));
        assertEquals(1, trainee1.getTrainings().size());
        assertEquals(1, trainer1.getTrainings().size());

        assertEquals(tr1, tr1);
        assertEquals(tr1, tr1Copy);
        assertNotEquals(tr1, tr2);
        assertNotEquals(tr1, "other");
        assertEquals(tr1.hashCode(), tr2.hashCode());
        assertTrue(tr1.toString().contains("Cardio"));
    }
}
