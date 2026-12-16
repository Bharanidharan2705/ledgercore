package com.ledgercore.config;

import io.zonky.test.db.postgres.embedded.EmbeddedPostgres;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import javax.sql.DataSource;
import java.io.IOException;

/**
 * Starts an in-process PostgreSQL instance when {@code ledgercore.embedded-pg.enabled=true}
 * (used by the {@code local-pg} profile and integration tests).
 */
@Configuration
@ConditionalOnProperty(prefix = "ledgercore.embedded-pg", name = "enabled", havingValue = "true")
public class EmbeddedPostgresConfig {

    private static final Logger log = LoggerFactory.getLogger(EmbeddedPostgresConfig.class);
    private EmbeddedPostgres embeddedPostgres;

    @Bean
    public DataSource dataSource(@Value("${ledgercore.embedded-pg.port:0}") int port) throws IOException {
        EmbeddedPostgres.Builder builder = EmbeddedPostgres.builder();
        if (port > 0) {
            builder.setPort(port);
        }
        this.embeddedPostgres = builder.start();
        log.info("Started embedded PostgreSQL on port {}", this.embeddedPostgres.getPort());
        return this.embeddedPostgres.getPostgresDatabase();
    }

    @PreDestroy
    public void stop() {
        if (this.embeddedPostgres != null) {
            try {
                this.embeddedPostgres.close();
                log.info("Stopped embedded PostgreSQL");
            } catch (IOException ex) {
                log.warn("Failed to close embedded PostgreSQL cleanly", ex);
            }
        }
    }
}
