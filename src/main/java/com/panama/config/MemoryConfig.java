
package com.panama.config;

import com.panama.integration.ForeignMemoryOffHeapStore;
import com.panama.integration.MemoryIntegration;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class MemoryConfig {

    /**
     * Creates the off-heap memory integration.
     *
     * Capacity:
     * 1,000,000 double values
     *
     * Memory per double:
     * 8 bytes
     *
     * Requested storage capacity:
     * 8,000,000 bytes (approximately 7.63 MiB)
     */
    @Bean(destroyMethod = "close")
    public MemoryIntegration memoryIntegration() {

        int capacity = 1_000_000;

        ForeignMemoryOffHeapStore offHeapStore =
                new ForeignMemoryOffHeapStore(capacity);

        return new MemoryIntegration(
                offHeapStore,
                capacity
        );
    }
}
