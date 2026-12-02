package dao;

import domain.User;
import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserDaoTest {

    @Mock
    private EntityManager entityManager;

    @Mock
    private TypedQuery<User> userQuery;

    @Mock
    private TypedQuery<Long> countQuery;

    @Mock
    private TypedQuery<String> stringQuery;

    private UserDao userDao;

    @BeforeEach
    void setUp() {
        userDao = new UserDao();
        userDao.setEntityManager(entityManager);
    }

    @Test
    void findByUsername_shouldReturnUserWhenFoundAndEmptyWhenNotFound() {
        User user = new User(1L, "John", "Smith", "John.Smith", "pass123456", true);
        when(entityManager.createQuery(anyString(), eq(User.class))).thenReturn(userQuery);
        when(userQuery.setParameter("username", "John.Smith")).thenReturn(userQuery);
        when(userQuery.getResultList()).thenReturn(List.of(user));

        Optional<User> found = userDao.findByUsername("John.Smith");
        assertTrue(found.isPresent());
        assertEquals("John.Smith", found.get().getUsername());

        when(userQuery.setParameter("username", "Unknown")).thenReturn(userQuery);
        when(userQuery.getResultList()).thenReturn(List.of());
        assertTrue(userDao.findByUsername("Unknown").isEmpty());
    }

    @Test
    void existsByUsername_shouldReturnTrueWhenCountPositiveAndFalseWhenZero() {
        when(entityManager.createQuery(anyString(), eq(Long.class))).thenReturn(countQuery);
        when(countQuery.setParameter("username", "John.Smith")).thenReturn(countQuery);
        when(countQuery.getSingleResult()).thenReturn(1L);

        assertTrue(userDao.existsByUsername("John.Smith"));

        when(countQuery.setParameter("username", "Missing")).thenReturn(countQuery);
        when(countQuery.getSingleResult()).thenReturn(0L);

        assertFalse(userDao.existsByUsername("Missing"));
    }

    @Test
    void findUsernamesStartingWith_shouldAppendWildcardAndReturnMatches() {
        when(entityManager.createQuery(anyString(), eq(String.class))).thenReturn(stringQuery);
        when(stringQuery.setParameter("prefix", "John.Smith%")).thenReturn(stringQuery);
        when(stringQuery.getResultList()).thenReturn(List.of("John.Smith", "John.Smith1"));

        List<String> result = userDao.findUsernamesStartingWith("John.Smith");

        assertEquals(List.of("John.Smith", "John.Smith1"), result);
    }
}
