package antoniosanp.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

import java.time.Clock;

@Configuration
public class SchedulingConfig {

    @Bean
    public Clock systemClock() {
        return Clock.systemUTC();
    }

    @Configuration
    @EnableScheduling
    @ConditionalOnProperty(
            name = "gym.security.blacklist.scheduling-enabled",
            havingValue = "true",
            matchIfMissing = true
    )
    static class TaskSchedulingConfiguration {
    }
}
