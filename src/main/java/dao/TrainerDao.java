package dao;

import domain.Trainer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Repository
public class TrainerDao {

    private static final Logger log = LoggerFactory.getLogger(TrainerDao.class);

    private Map<Long, Trainer> storage;

    @Autowired
    @Qualifier("trainerStorage")
    public void setStorage(Map<Long, Trainer> storage) {
        this.storage = storage;
    }

    // Calculates next sequential ID based on the maximum existing key
    public Long calculateNextId() {
        return storage.keySet().stream()
                .mapToLong(Long::longValue)
                .max()
                .orElse(0L) + 1L;
    }

    public Trainer save(Trainer trainer) {
        if (trainer == null) {
            throw new IllegalArgumentException("Trainer cannot be null");
        }
        if (trainer.getId() == null) {
            trainer.setId(calculateNextId());
        }
        storage.put(trainer.getId(), trainer);
        log.debug("Saved trainer in storage with id={}", trainer.getId());
        return trainer;
    }

    public Optional<Trainer> findById(Long id) {
        return Optional.ofNullable(storage.get(id));
    }

    public List<Trainer> findAll() {
        return new ArrayList<>(storage.values());
    }
}
