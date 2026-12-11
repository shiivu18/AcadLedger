package com.acadledger.config;

import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;
import org.springframework.core.env.MapPropertySource;
import org.springframework.mock.env.MockEnvironment;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class NeonDatabaseEnvironmentPostProcessorTest {

    private final NeonDatabaseEnvironmentPostProcessor processor = new NeonDatabaseEnvironmentPostProcessor();

    @Test
    void translatesPooledNeonDatabaseUrlToJdbcAndDirectFlywayUrl() {
        MockEnvironment env = new MockEnvironment();
        env.getPropertySources().addFirst(new MapPropertySource("test", Map.of(
                "DATABASE_URL",
                "postgresql://user1:pass%231@ep-example-pooler.ap-southeast-1.aws.neon.tech/neondb?sslmode=require&channel_binding=require"
        )));

        processor.postProcessEnvironment(env, new SpringApplication());

        assertEquals(
                "jdbc:postgresql://ep-example-pooler.ap-southeast-1.aws.neon.tech/neondb?sslmode=require&prepareThreshold=0",
                env.getProperty("spring.datasource.url")
        );
        assertEquals("user1", env.getProperty("spring.datasource.username"));
        assertEquals("pass#1", env.getProperty("spring.datasource.password"));
        assertEquals(
                "jdbc:postgresql://ep-example.ap-southeast-1.aws.neon.tech/neondb?sslmode=require",
                env.getProperty("spring.flyway.url")
        );
        assertEquals("user1", env.getProperty("spring.flyway.user"));
        assertEquals("pass#1", env.getProperty("spring.flyway.password"));
    }

    @Test
    void respectsExplicitDbUrlOverDatabaseUrl() {
        MockEnvironment env = new MockEnvironment();
        env.getPropertySources().addFirst(new MapPropertySource("test", Map.of(
                "DB_URL", "jdbc:postgresql://localhost:5432/acadledger",
                "DATABASE_URL", "postgresql://u:p@ep-example-pooler.aws.neon.tech/neondb?sslmode=require"
        )));

        processor.postProcessEnvironment(env, new SpringApplication());

        assertNull(env.getProperty("spring.datasource.url"));
    }
}
