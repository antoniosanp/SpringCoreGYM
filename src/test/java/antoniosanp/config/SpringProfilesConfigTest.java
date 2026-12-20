package antoniosanp.config;

import org.junit.jupiter.api.Test;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.support.ResourcePropertySource;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class SpringProfilesConfigTest {

    private static final Map<String, Object> MOCK_DOTENV = Map.ofEntries(
            Map.entry("APP_NAME", "gym-crm"),
            Map.entry("SPRING_PROFILES_ACTIVE", "dev"),
            Map.entry("SERVER_PORT", "8080"),
            Map.entry("DB_DRIVER", "org.postgresql.Driver"),
            Map.entry("FLYWAY_ENABLED", "true"),
            Map.entry("FLYWAY_BASELINE_ON_MIGRATE", "true"),
            Map.entry("FLYWAY_BASELINE_VERSION", "1"),
            Map.entry("ACTUATOR_EXPOSED_ENDPOINTS", "health,info,metrics,prometheus"),
            Map.entry("ACTUATOR_HEALTH_SHOW_DETAILS", "always"),
            Map.entry("MEMORY_HEALTH_THRESHOLD_PERCENT", "90"),
            Map.entry("JWT_SECRET", "0123456789abcdef0123456789abcdef-mock-dotenv-key"),
            Map.entry("JWT_ACCESS_EXPIRATION_MS", "900000"),
            Map.entry("JWT_REFRESH_EXPIRATION_MS", "604800000"),
            Map.entry("BRUTE_FORCE_MAX_ATTEMPTS", "3"),
            Map.entry("BRUTE_FORCE_LOCK_DURATION_MINUTES", "5"),
            Map.entry("BRUTE_FORCE_MAX_TRACKED_USERS", "10000"),
            Map.entry("BLACKLIST_CLEANUP_CRON", "0 */30 * * * *"),
            Map.entry("CORS_ALLOWED_ORIGINS", "http://localhost:3000,http://localhost:4200"),
            Map.entry("DEV_ENV_NAME", "dev"),
            Map.entry("DEV_DB_URL", "jdbc:postgresql://localhost:55432/gym_crm_dev"),
            Map.entry("DEV_DB_USERNAME", "gym_user"),
            Map.entry("DEV_DB_PASSWORD", "gym_password"),
            Map.entry("DEV_DB_POOL_NAME", "GymHikariPool-DEV"),
            Map.entry("DEV_DB_POOL_MAX_SIZE", "10"),
            Map.entry("DEV_DB_POOL_MIN_IDLE", "2"),
            Map.entry("DEV_JPA_DDL_AUTO", "validate"),
            Map.entry("DEV_JPA_SHOW_SQL", "false"),
            Map.entry("DEV_JPA_FORMAT_SQL", "true"),
            Map.entry("TEST_ENV_NAME", "test"),
            Map.entry("TEST_DB_URL", "jdbc:postgresql://localhost:55432/gym_crm_test"),
            Map.entry("TEST_DB_USERNAME", "gym_user"),
            Map.entry("TEST_DB_PASSWORD", "gym_password"),
            Map.entry("TEST_DB_POOL_NAME", "GymHikariPool-TEST"),
            Map.entry("TEST_DB_POOL_MAX_SIZE", "5"),
            Map.entry("TEST_DB_POOL_MIN_IDLE", "1"),
            Map.entry("TEST_JPA_DDL_AUTO", "validate"),
            Map.entry("TEST_JPA_SHOW_SQL", "false"),
            Map.entry("TEST_JPA_FORMAT_SQL", "true"),
            Map.entry("PROD_ENV_NAME", "prod"),
            Map.entry("PROD_DB_URL", "jdbc:postgresql://aws-0-us-east-1.pooler.supabase.com:6543/postgres?sslmode=require&prepareThreshold=0"),
            Map.entry("PROD_FLYWAY_URL", "jdbc:postgresql://aws-0-us-east-1.pooler.supabase.com:5432/postgres?sslmode=require"),
            Map.entry("PROD_DB_USERNAME", "postgres.projectref"),
            Map.entry("PROD_DB_PASSWORD", "supabase_secret"),
            Map.entry("PROD_DB_POOL_NAME", "GymHikariPool-PROD"),
            Map.entry("PROD_DB_POOL_MAX_SIZE", "15"),
            Map.entry("PROD_DB_POOL_MIN_IDLE", "3"),
            Map.entry("PROD_JPA_DDL_AUTO", "validate"),
            Map.entry("PROD_JPA_SHOW_SQL", "false"),
            Map.entry("PROD_JPA_FORMAT_SQL", "false")
    );

    @Test
    void profilesDevTestAndProd_shouldResolveDistinctDatabasePropertiesFromEnvWithoutHardcodedCredentials() throws IOException {
        StandardEnvironment devEnv = loadProfileEnvironment("dev");
        StandardEnvironment testEnv = loadProfileEnvironment("test");
        StandardEnvironment prodEnv = loadProfileEnvironment("prod");

        String devUrl = devEnv.getProperty("spring.datasource.url");
        String testUrl = testEnv.getProperty("spring.datasource.url");
        String prodUrl = prodEnv.getProperty("spring.datasource.url");

        assertNotEquals(devUrl, testUrl);
        assertNotEquals(devUrl, prodUrl);
        assertNotEquals(testUrl, prodUrl);

        assertTrue(devUrl.endsWith("/gym_crm_dev"));
        assertTrue(testUrl.endsWith("/gym_crm_test"));
        assertTrue(prodUrl.contains("pooler.supabase.com"));

        assertEquals("GymHikariPool-DEV", devEnv.getProperty("spring.datasource.hikari.pool-name"));
        assertEquals("GymHikariPool-TEST", testEnv.getProperty("spring.datasource.hikari.pool-name"));
        assertEquals("GymHikariPool-PROD", prodEnv.getProperty("spring.datasource.hikari.pool-name"));

        assertEquals("always", prodEnv.getProperty("management.endpoint.health.show-details"));

        for (String profile : new String[]{"dev", "test", "prod"}) {
            String raw = new ClassPathResource("application-" + profile + ".properties")
                    .getContentAsString(StandardCharsets.UTF_8);
            assertFalse(raw.contains("jdbc:postgresql://"), "Profile " + profile + " must reference .env variables");
        }
    }

    @Test
    void flywayPropertiesAndMigrationScripts_shouldConfigureBaselineSessionModeUrlAndVersionedSql() throws IOException {
        StandardEnvironment devEnv = loadProfileEnvironment("dev");
        StandardEnvironment testEnv = loadProfileEnvironment("test");
        StandardEnvironment prodEnv = loadProfileEnvironment("prod");

        for (StandardEnvironment env : new StandardEnvironment[]{devEnv, testEnv, prodEnv}) {
            assertEquals("true", env.getProperty("spring.flyway.enabled"));
            assertEquals("classpath:db/migration", env.getProperty("spring.flyway.locations"));
            assertEquals("true", env.getProperty("spring.flyway.baseline-on-migrate"));
            assertEquals("1", env.getProperty("spring.flyway.baseline-version"));
        }

        assertNull(devEnv.getProperty("spring.flyway.url"));
        assertNull(testEnv.getProperty("spring.flyway.url"));

        String prodFlywayUrl = prodEnv.getProperty("spring.flyway.url");
        assertNotNull(prodFlywayUrl);
        assertTrue(prodFlywayUrl.contains("pooler.supabase.com:5432"));
        assertEquals("postgres.projectref", prodEnv.getProperty("spring.flyway.user"));
        assertEquals("supabase_secret", prodEnv.getProperty("spring.flyway.password"));

        assertFalse(new ClassPathResource("db/init.sql").exists(), "Legacy db/init.sql must be replaced by Flyway V1");

        ClassPathResource v1 = new ClassPathResource("db/migration/V1__init_schema.sql");
        ClassPathResource v2 = new ClassPathResource("db/migration/V2__create_revoked_tokens.sql");
        assertTrue(v1.exists());
        assertTrue(v2.exists());

        String v1Sql = v1.getContentAsString(StandardCharsets.UTF_8);
        assertTrue(v1Sql.contains("CREATE TABLE IF NOT EXISTS users"));
        assertTrue(v1Sql.contains("INSERT INTO training_types"));

        String v2Sql = v2.getContentAsString(StandardCharsets.UTF_8);
        assertTrue(v2Sql.contains("CREATE TABLE IF NOT EXISTS revoked_tokens"));
        assertTrue(v2Sql.contains("idx_revoked_tokens_expires_at"));

        assertEquals("0123456789abcdef0123456789abcdef-mock-dotenv-key", devEnv.getProperty("gym.security.jwt.secret"));
        assertEquals("900000", devEnv.getProperty("gym.security.jwt.access-expiration-ms"));
        assertEquals("604800000", devEnv.getProperty("gym.security.jwt.refresh-expiration-ms"));
        assertEquals("3", devEnv.getProperty("gym.security.brute-force.max-attempts"));
        assertEquals("5", devEnv.getProperty("gym.security.brute-force.lock-duration-minutes"));
        assertEquals("http://localhost:3000,http://localhost:4200", devEnv.getProperty("gym.security.cors.allowed-origins"));
    }

    private StandardEnvironment loadProfileEnvironment(String profile) throws IOException {
        StandardEnvironment env = new StandardEnvironment();
        env.getPropertySources().addFirst(new ResourcePropertySource(new ClassPathResource("application.properties")));
        env.getPropertySources().addFirst(new ResourcePropertySource(new ClassPathResource("application-" + profile + ".properties")));
        env.getPropertySources().addFirst(new MapPropertySource("dotenv", MOCK_DOTENV));
        return env;
    }
}
