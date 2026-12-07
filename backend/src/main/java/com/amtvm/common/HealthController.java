package com.amtvm.common;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Health endpoint used to prove the full stack is wired correctly:
 * React -> Spring Boot -> MySQL.
 *
 * <p>Phase 1 scope only. This is replaced/augmented by Actuator in later phases.</p>
 */
@RestController
@RequestMapping("/api")
public class HealthController {

    private static final Logger log = LoggerFactory.getLogger(HealthController.class);

    private final JdbcTemplate jdbcTemplate;

    public HealthController(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @GetMapping("/health")
    public ResponseEntity<Map<String, Object>> health() {
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("application", "AMTVM");
        response.put("phase", 1);
        response.put("timestamp", Instant.now().toString());

        Map<String, Object> database = new LinkedHashMap<>();
        try {
            Integer one = jdbcTemplate.queryForObject("SELECT 1", Integer.class);
            String version = jdbcTemplate.queryForObject("SELECT VERSION()", String.class);
            String schema = jdbcTemplate.queryForObject("SELECT DATABASE()", String.class);

            database.put("status", (one != null && one == 1) ? "UP" : "DOWN");
            database.put("serverVersion", version);
            database.put("schema", schema);
            response.put("status", "UP");
        } catch (Exception ex) {
            log.warn("Database health check failed: {}", ex.getMessage());
            database.put("status", "DOWN");
            database.put("error", ex.getMessage());
            response.put("status", "DEGRADED");
        }

        response.put("database", database);
        return ResponseEntity.ok(response);
    }
}
