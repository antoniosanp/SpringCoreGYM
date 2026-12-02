package database;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import domain.Trainee;
import domain.Trainer;
import domain.Training;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.BeansException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.stereotype.Component;

import java.io.InputStream;
import java.util.List;
import java.util.Map;

@Component
public class StorageInitializerBeanPostProcessor implements BeanPostProcessor {

    private static final Logger log = LoggerFactory.getLogger(StorageInitializerBeanPostProcessor.class);

    private String initFilePath;
    private final ObjectMapper objectMapper;

    public StorageInitializerBeanPostProcessor() {
        this.objectMapper = new ObjectMapper();
        this.objectMapper.registerModule(new JavaTimeModule());
    }

    @Value("${storage.init.file}")
    public void setInitFilePath(String initFilePath) {
        this.initFilePath = initFilePath;
    }

    @Override
    @SuppressWarnings("unchecked")
    public Object postProcessAfterInitialization(Object bean, String beanName) throws BeansException {
        if (!"traineeStorage".equals(beanName) && !"trainerStorage".equals(beanName) && !"trainingStorage".equals(beanName)) {
            return bean;
        }

        if (initFilePath == null || initFilePath.isBlank()) {
            return bean;
        }

        try (InputStream is = getClass().getClassLoader().getResourceAsStream(initFilePath)) {
            if (is == null) {
                log.warn("Initial data file not found in classpath: {}", initFilePath);
                return bean;
            }

            JsonNode root = objectMapper.readTree(is);

            if ("traineeStorage".equals(beanName) && root.has("trainees")) {
                Map<Long, Trainee> storage = (Map<Long, Trainee>) bean;
                List<Trainee> trainees = objectMapper.convertValue(root.get("trainees"), new TypeReference<List<Trainee>>() {});
                for (Trainee trainee : trainees) {
                    storage.put(trainee.getId(), trainee);
                }
                log.info("Initialized traineeStorage with {} records from {}", storage.size(), initFilePath);
            } else if ("trainerStorage".equals(beanName) && root.has("trainers")) {
                Map<Long, Trainer> storage = (Map<Long, Trainer>) bean;
                List<Trainer> trainers = objectMapper.convertValue(root.get("trainers"), new TypeReference<List<Trainer>>() {});
                for (Trainer trainer : trainers) {
                    storage.put(trainer.getId(), trainer);
                }
                log.info("Initialized trainerStorage with {} records from {}", storage.size(), initFilePath);
            } else if ("trainingStorage".equals(beanName) && root.has("trainings")) {
                Map<Long, Training> storage = (Map<Long, Training>) bean;
                List<Training> trainings = objectMapper.convertValue(root.get("trainings"), new TypeReference<List<Training>>() {});
                for (Training training : trainings) {
                    storage.put(training.getId(), training);
                }
                log.info("Initialized trainingStorage with {} records from {}", storage.size(), initFilePath);
            }
        } catch (Exception e) {
            log.error("Failed to initialize storage bean {} from file {}", beanName, initFilePath, e);
        }

        return bean;
    }
}
