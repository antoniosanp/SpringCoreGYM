package database;

import domain.Trainee;
import domain.Trainer;
import domain.Training;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class StorageInitializerBeanPostProcessorTest {

    private StorageInitializerBeanPostProcessor postProcessor;

    @BeforeEach
    void setUp() {
        postProcessor = new StorageInitializerBeanPostProcessor();
        postProcessor.setInitFilePath("initial-data.json");
    }

    @Test
    void postProcessAfterInitialization_shouldPopulateAllThreeStorageMapsFromJsonFile() {
        Map<Long, Trainee> traineeStorage = new HashMap<>();
        Map<Long, Trainer> trainerStorage = new HashMap<>();
        Map<Long, Training> trainingStorage = new HashMap<>();

        postProcessor.postProcessAfterInitialization(traineeStorage, "traineeStorage");
        postProcessor.postProcessAfterInitialization(trainerStorage, "trainerStorage");
        postProcessor.postProcessAfterInitialization(trainingStorage, "trainingStorage");

        assertEquals(2, traineeStorage.size());
        assertEquals("John.Smith", traineeStorage.get(1L).getUserName());
        assertEquals(1, trainerStorage.size());
        assertEquals("Michael.Brown", trainerStorage.get(1L).getUserName());
        assertEquals(1, trainingStorage.size());
        assertEquals("Initial Strength Workout", trainingStorage.get(1L).getName());
    }
}
