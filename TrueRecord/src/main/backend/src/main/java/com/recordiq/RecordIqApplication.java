package com.recordiq;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;

/**
 * RecordIQ Platform - Phase 1 (Foundation)
 * <p>
 * Boots the core: Authentication & RBAC, Licensing, Organization/Multi-Tenancy
 * scaffolding, and CSV/Excel Import.
 */
@SpringBootApplication
@EnableAsync
public class RecordIqApplication {

    public static void main(String[] args) {
        SpringApplication.run(RecordIqApplication.class, args);
    }
}
