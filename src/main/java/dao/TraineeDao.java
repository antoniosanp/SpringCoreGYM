package dao;

import domain.Trainee;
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
public class TraineeDao {

    private static final Logger log = LoggerFactory.getLogger(TraineeDao.class);

    private Map<Long, Trainee> storage;

    @Autowired
    @Qualifier("traineeStorage")
    public void setStorage(Map<Long, Trainee> storage) {
        this.storage = storage;
    }

    // Calculates next sequential ID based on the maximum existing key
    public Long calculateNextId() {
        return storage.keySet().stream()
                .mapToLong(Long::longValue)
                .max()
                .orElse(0L) + 1L;
    }

    public Trainee save(Trainee trainee) {
        if (trainee == null) {
            throw new IllegalArgumentException("Trainee cannot be null");
        }
        if (trainee.getId() == null) {
            trainee.setId(calculateNextId());
        }
        storage.put(trainee.getId(), trainee);
        log.debug("Saved trainee in storage with id={}", trainee.getId());
        return trainee;
    }

    public Optional<Trainee> findById(Long id) {
        return Optional.ofNullable(storage.get(id));
    }

    public List<Trainee> findAll() {
        return new ArrayList<>(storage.values());
    }

    public boolean delete(Long id) {
        Trainee removed = storage.remove(id);
        log.debug("Deleted trainee from storage with id={}, existed={}", id, removed != null);
        return removed != null;
    }
}
