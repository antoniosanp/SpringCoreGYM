package antoniosanp.workload.config;

import org.junit.jupiter.api.Test;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.support.ResourcePropertySource;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WorkloadProfilesConfigTest {

    private static final Map<String, Object> MOCK_DOTENV = Map.ofEntries(
            Map.entry("SPRING_PROFILES_ACTIVE", "dev"),
            Map.entry("WORKLOAD_SERVICE_PORT", "8081"),
            Map.entry("DB_DRIVER", "org.postgresql.Driver"),
            Map.entry("FLYWAY_ENABLED", "true"),
            Map.entry("FLYWAY_BASELINE_ON_MIGRATE", "true"),
            Map.entry("FLYWAY_BASELINE_VERSION", "1"),
            Map.entry("JWT_SECRET", "0123456789abcdef0123456789abcdef-mock-dotenv-key"),
            Map.entry("WORKLOAD_DEV_ENV_NAME", "dev"),
            Map.entry("WORKLOAD_DEV_DB_URL", "jdbc:postgresql://localhost:55432/workload_dev"),
            Map.entry("WORKLOAD_DEV_DB_USERNAME", "gym_user"),
            Map.entry("WORKLOAD_DEV_DB_PASSWORD", "gym_password"),
            Map.entry("WORKLOAD_DEV_DB_POOL_NAME", "WorkloadHikariPool-DEV"),
            Map.entry("WORKLOAD_DEV_DB_POOL_MAX_SIZE", "10"),
            Map.entry("WORKLOAD_DEV_DB_POOL_MIN_IDLE", "2"),
            Map.entry("WORKLOAD_DEV_JPA_DDL_AUTO", "validate"),
            Map.entry("WORKLOAD_DEV_JPA_SHOW_SQL", "false"),
            Map.entry("WORKLOAD_DEV_JPA_FORMAT_SQL", "true"),
            Map.entry("WORKLOAD_TEST_ENV_NAME", "test"),
            Map.entry("WORKLOAD_TEST_DB_URL", "jdbc:postgresql://localhost:55432/workload_test"),
            Map.entry("WORKLOAD_TEST_DB_USERNAME", "gym_user"),
            Map.entry("WORKLOAD_TEST_DB_PASSWORD", "gym_password"),
            Map.entry("WORKLOAD_TEST_DB_POOL_NAME", "WorkloadHikariPool-TEST"),
            Map.entry("WORKLOAD_TEST_DB_POOL_MAX_SIZE", "5"),
            Map.entry("WORKLOAD_TEST_DB_POOL_MIN_IDLE", "1"),
            Map.entry("WORKLOAD_TEST_JPA_DDL_AUTO", "validate"),
            Map.entry("WORKLOAD_TEST_JPA_SHOW_SQL", "false"),
            Map.entry("WORKLOAD_TEST_JPA_FORMAT_SQL", "true"),
            Map.entry("WORKLOAD_PROD_ENV_NAME", "prod"),
            Map.entry("WORKLOAD_PROD_DB_URL", "jdbc:postgresql://localhost:55432/workload_prod"),
            Map.entry("WORKLOAD_PROD_DB_USERNAME", "gym_user"),
            Map.entry("WORKLOAD_PROD_DB_PASSWORD", "gym_password"),
            Map.entry("WORKLOAD_PROD_DB_POOL_NAME", "WorkloadHikariPool-PROD"),
            Map.entry("WORKLOAD_PROD_DB_POOL_MAX_SIZE", "15"),
            Map.entry("WORKLOAD_PROD_DB_POOL_MIN_IDLE", "3"),
            Map.entry("WORKLOAD_PROD_JPA_DDL_AUTO", "validate"),
            Map.entry("WORKLOAD_PROD_JPA_SHOW_SQL", "false"),
            Map.entry("WORKLOAD_PROD_JPA_FORMAT_SQL", "false")
    );

    @Test
    void profilesDevTestAndProd_shouldResolveDistinctDatabasePropertiesFromEnv() throws IOException {
        StandardEnvironment devEnv = loadProfileEnvironment("dev");
        StandardEnvironment testEnv = loadProfileEnvironment("test");
        StandardEnvironment prodEnv = loadProfileEnvironment("prod");

        String devUrl = devEnv.getProperty("spring.datasource.url");
        String testUrl = testEnv.getProperty("spring.datasource.url");
        String prodUrl = prodEnv.getProperty("spring.datasource.url");

        assertNotEquals(devUrl, testUrl);
        assertNotEquals(devUrl, prodUrl);
        assertNotEquals(testUrl, prodUrl);

        assertTrue(devUrl.endsWith("/workload_dev"));
        assertTrue(testUrl.endsWith("/workload_test"));
        assertTrue(prodUrl.endsWith("/workload_prod"));

        assertEquals("WorkloadHikariPool-DEV", devEnv.getProperty("spring.datasource.hikari.pool-name"));
        assertEquals("WorkloadHikariPool-TEST", testEnv.getProperty("spring.datasource.hikari.pool-name"));
        assertEquals("WorkloadHikariPool-PROD", prodEnv.getProperty("spring.datasource.hikari.pool-name"));

        assertEquals("dev", devEnv.getProperty("management.metrics.tags.environment"));
        assertEquals("test", testEnv.getProperty("management.metrics.tags.environment"));
        assertEquals("prod", prodEnv.getProperty("management.metrics.tags.environment"));

        assertEquals("false", testEnv.getProperty("eureka.client.enabled"));

        for (String profile : new String[]{"dev", "test", "prod"}) {
            String raw = new ClassPathResource("application-" + profile + ".properties")
                    .getContentAsString(StandardCharsets.UTF_8);
            assertFalse(raw.contains("jdbc:postgresql://"), "Profile " + profile + " must reference .env variables");
        }
    }

    @Test
    void flywayPropertiesAndMigrationScript_shouldBeConfiguredForLocalPostgres() throws IOException {
        StandardEnvironment devEnv = loadProfileEnvironment("dev");
        StandardEnvironment testEnv = loadProfileEnvironment("test");
        StandardEnvironment prodEnv = loadProfileEnvironment("prod");

        for (StandardEnvironment env : new StandardEnvironment[]{devEnv, testEnv, prodEnv}) {
            assertEquals("true", env.getProperty("spring.flyway.enabled"));
            assertEquals("classpath:db/migration", env.getProperty("spring.flyway.locations"));
            assertEquals("true", env.getProperty("spring.flyway.baseline-on-migrate"));
            assertEquals("1", env.getProperty("spring.flyway.baseline-version"));
            assertNull(env.getProperty("spring.flyway.url"));
        }

        ClassPathResource v1 = new ClassPathResource("db/migration/V1__init_workload_schema.sql");
        assertTrue(v1.exists());
        String sql = v1.getContentAsString(StandardCharsets.UTF_8);
        assertTrue(sql.contains("CREATE TABLE IF NOT EXISTS trainer_workloads"));
        assertTrue(sql.contains("CREATE TABLE IF NOT EXISTS monthly_workloads"));
        assertTrue(sql.contains("uk_trainer_year_month"));
        assertTrue(sql.contains("ON DELETE CASCADE"));

        String baseProps = new ClassPathResource("application.properties")
                .getContentAsString(StandardCharsets.UTF_8);
        assertFalse(baseProps.contains("jdbc:h2:"));
        assertEquals("org.postgresql.Driver", devEnv.getProperty("spring.datasource.driver-class-name"));
        assertEquals("0123456789abcdef0123456789abcdef-mock-dotenv-key", devEnv.getProperty("gym.security.jwt.secret"));
    }

    private StandardEnvironment loadProfileEnvironment(String profile) throws IOException {
        StandardEnvironment env = new StandardEnvironment();
        env.getPropertySources().addFirst(new ResourcePropertySource(new ClassPathResource("application.properties")));
        env.getPropertySources().addFirst(new ResourcePropertySource(new ClassPathResource("application-" + profile + ".properties")));
        env.getPropertySources().addFirst(new MapPropertySource("dotenv", MOCK_DOTENV));
        return env;
    }
}
