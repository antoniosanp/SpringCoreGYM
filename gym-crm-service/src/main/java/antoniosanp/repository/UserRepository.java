package antoniosanp.repository;

import antoniosanp.domain.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByUsername(String username);

    boolean existsByUsername(String username);

    @Query("SELECT u.username FROM User u WHERE u.username LIKE CONCAT(:prefix, '%')")
    List<String> findUsernamesStartingWith(@Param("prefix") String prefix);
}
