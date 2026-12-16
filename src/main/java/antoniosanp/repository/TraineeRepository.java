package antoniosanp.repository;

import antoniosanp.domain.Trainee;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface TraineeRepository extends JpaRepository<Trainee, Long> {

    @Query("""
            SELECT DISTINCT t FROM Trainee t
            JOIN FETCH t.user
            LEFT JOIN FETCH t.trainers tr
            LEFT JOIN FETCH tr.user
            LEFT JOIN FETCH tr.specialization
            WHERE t.user.username = :username
            """)
    Optional<Trainee> findByUsername(@Param("username") String username);

    boolean existsByUserId(Long userId);

    long countByUserIsActiveTrue();
}
