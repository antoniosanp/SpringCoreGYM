package antoniosanp.repository;

import antoniosanp.domain.Trainer;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface TrainerRepository extends JpaRepository<Trainer, Long> {

    @Query("""
            SELECT DISTINCT t FROM Trainer t
            JOIN FETCH t.user
            JOIN FETCH t.specialization
            LEFT JOIN FETCH t.trainees tn
            LEFT JOIN FETCH tn.user
            WHERE t.user.username = :username
            """)
    Optional<Trainer> findByUsername(@Param("username") String username);

    @Query("""
            SELECT DISTINCT t FROM Trainer t
            JOIN FETCH t.user
            JOIN FETCH t.specialization
            WHERE t.user.username IN :usernames
            """)
    List<Trainer> findByUsernames(@Param("usernames") Collection<String> usernames);

    @Query("""
            SELECT tr FROM Trainer tr
            JOIN FETCH tr.user u
            JOIN FETCH tr.specialization
            WHERE u.isActive = true
            AND NOT EXISTS (
                SELECT 1 FROM Trainee tn
                JOIN tn.trainers assigned
                WHERE tn.user.username = :traineeUsername
                AND assigned.id = tr.id
            )
            ORDER BY tr.id ASC
            """)
    List<Trainer> findUnassignedActiveByTraineeUsername(@Param("traineeUsername") String traineeUsername);

    boolean existsByUserId(Long userId);

    long countByUserIsActiveTrue();
}
