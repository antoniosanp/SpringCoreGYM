package util;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CredentialsGeneratorTest {

    private CredentialsGenerator credentialsGenerator;

    @BeforeEach
    void setUp() {
        credentialsGenerator = new CredentialsGenerator();
    }

    @Test
    void generateUsername_shouldConcatenateFirstAndLastNameWithDot() {
        // Should return "John.Smith" when no collisions exist
        String username = credentialsGenerator.generateUsername("John", "Smith", Collections.emptyList());
        assertEquals("John.Smith", username);
    }

    @Test
    void generateUsername_shouldHandleNullExistingUsernamesCollection() {
        // Should return base username if existingUsernames collection is null
        String username = credentialsGenerator.generateUsername("John", "Smith", null);
        assertEquals("John.Smith", username);
    }

    @Test
    void generateUsername_shouldAddSerialNumberOneWhenBaseUsernameExists() {
        // Should append serial 1 when "John.Smith" already exists
        List<String> existing = List.of("John.Smith");
        String username = credentialsGenerator.generateUsername("John", "Smith", existing);
        assertEquals("John.Smith1", username);
    }

    @Test
    void generateUsername_shouldIncrementSerialNumberSequentiallyOnMultipleCollisions() {
        // Should find the next available serial number (3) when base, 1, and 2 are taken
        List<String> existing = List.of("John.Smith", "John.Smith1", "John.Smith2");
        String username = credentialsGenerator.generateUsername("John", "Smith", existing);
        assertEquals("John.Smith3", username);
    }

    @Test
    void generateUsername_shouldTrimWhitespaceAndThrowOnNullOrBlankNames() {
        String trimmed = credentialsGenerator.generateUsername("  Alice ", " Johnson  ", Collections.emptyList());
        assertEquals("Alice.Johnson", trimmed);

        IllegalArgumentException ex1 = assertThrows(IllegalArgumentException.class,
                () -> credentialsGenerator.generateUsername("", "Smith", Collections.emptyList()));
        assertEquals("First name and last name cannot be null or blank", ex1.getMessage());

        IllegalArgumentException ex2 = assertThrows(IllegalArgumentException.class,
                () -> credentialsGenerator.generateUsername("John", null, Collections.emptyList()));
        assertEquals("First name and last name cannot be null or blank", ex2.getMessage());
    }

    @Test
    void generatePassword_shouldReturnRandomAlphanumericStringOfTenCharacters() {
        // Password must be 10 alphanumeric characters and random across invocations
        String password1 = credentialsGenerator.generatePassword();
        String password2 = credentialsGenerator.generatePassword();

        assertNotNull(password1);
        assertEquals(10, password1.length());
        assertTrue(password1.matches("^[A-Za-z0-9]{10}$"));
        assertNotEquals(password1, password2);
    }
}
