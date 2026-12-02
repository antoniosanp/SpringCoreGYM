package util;

import org.springframework.stereotype.Component;

import java.security.SecureRandom;
import java.util.Collection;

@Component
public class CredentialsGenerator {

    private static final String ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789";
    private static final int PASSWORD_LENGTH = 10;
    private final SecureRandom secureRandom = new SecureRandom();

    // Calculates username as firstName.lastName and appends a serial number if a collision exists
    public String generateUsername(String firstName, String lastName, Collection<String> existingUsernames) {
        if (firstName == null || lastName == null || firstName.isBlank() || lastName.isBlank()) {
            throw new IllegalArgumentException("First name and last name cannot be null or blank");
        }

        String baseUsername = firstName.trim() + "." + lastName.trim();

        if (existingUsernames == null || !existingUsernames.contains(baseUsername)) {
            return baseUsername;
        }

        int serial = 1;
        while (existingUsernames.contains(baseUsername + serial)) {
            serial++;
        }

        return baseUsername + serial;
    }

    // Generates a random 10-character alphanumeric password
    public String generatePassword() {
        StringBuilder password = new StringBuilder(PASSWORD_LENGTH);
        for (int i = 0; i < PASSWORD_LENGTH; i++) {
            int randomIndex = secureRandom.nextInt(ALPHABET.length());
            password.append(ALPHABET.charAt(randomIndex));
        }
        return password.toString();
    }
}
