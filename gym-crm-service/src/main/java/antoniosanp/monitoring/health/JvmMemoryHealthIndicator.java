package antoniosanp.monitoring.health;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.HealthIndicator;
import org.springframework.stereotype.Component;

import java.util.function.Supplier;

@Component("jvmMemory")
public class JvmMemoryHealthIndicator implements HealthIndicator {

    private static final Logger log = LoggerFactory.getLogger(JvmMemoryHealthIndicator.class);

    public record MemorySnapshot(long usedBytes, long maxBytes) {
    }

    private final double thresholdPercent;
    private final Supplier<MemorySnapshot> memorySnapshotSupplier;

    @Autowired
    public JvmMemoryHealthIndicator(
            @Value("${gym.health.memory.threshold-percent}") double thresholdPercent
    ) {
        this(thresholdPercent, () -> {
            Runtime runtime = Runtime.getRuntime();
            long used = runtime.totalMemory() - runtime.freeMemory();
            long max = runtime.maxMemory();
            return new MemorySnapshot(used, max);
        });
    }

    JvmMemoryHealthIndicator(double thresholdPercent, Supplier<MemorySnapshot> memorySnapshotSupplier) {
        this.thresholdPercent = thresholdPercent;
        this.memorySnapshotSupplier = memorySnapshotSupplier;
    }

    @Override
    public Health health() {
        MemorySnapshot snapshot = memorySnapshotSupplier.get();
        double rawPercent = snapshot.maxBytes() > 0
                ? (snapshot.usedBytes() * 100.0) / snapshot.maxBytes()
                : 0.0;
        double usagePercent = Math.round(rawPercent * 100.0) / 100.0;

        Health.Builder builder = usagePercent < thresholdPercent ? Health.up() : Health.down();
        if (usagePercent >= thresholdPercent) {
            log.warn("JVM Heap memory usage {}% reached or exceeded threshold {}%", usagePercent, thresholdPercent);
        }

        return builder
                .withDetail("usedBytes", snapshot.usedBytes())
                .withDetail("maxBytes", snapshot.maxBytes())
                .withDetail("usagePercent", usagePercent)
                .withDetail("thresholdPercent", thresholdPercent)
                .build();
    }
}
