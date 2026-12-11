package com.acadledger.config;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.env.EnvironmentPostProcessor;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;

import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Translates standard libpq connection strings (DATABASE_URL / DATABASE_URL_UNPOOLED,
 * as provisioned by Neon, Render, or Railway) into Spring Boot JDBC and Flyway properties.
 * Automatically disables pgjdbc server-side prepared statements on -pooler (PgBouncer) hosts
 * and routes Flyway migrations to the direct (non-pooled) endpoint.
 */
public class NeonDatabaseEnvironmentPostProcessor implements EnvironmentPostProcessor {

    private static final String PROPERTY_SOURCE_NAME = "neonDatabaseUrlProperties";

    @Override
    public void postProcessEnvironment(ConfigurableEnvironment environment, SpringApplication application) {
        String explicitJdbcUrl = environment.getProperty("DB_URL");
        if (explicitJdbcUrl != null && !explicitJdbcUrl.isBlank()) {
            return;
        }

        String databaseUrl = environment.getProperty("DATABASE_URL");
        if (databaseUrl == null || databaseUrl.isBlank() || databaseUrl.startsWith("jdbc:")) {
            return;
        }

        if (!databaseUrl.startsWith("postgresql://") && !databaseUrl.startsWith("postgres://")) {
            return;
        }

        ParsedPgUri pooled = parseLibpqUri(databaseUrl);
        String unpooledRaw = environment.getProperty("DATABASE_URL_UNPOOLED");
        ParsedPgUri direct = (unpooledRaw != null && !unpooledRaw.isBlank())
                ? parseLibpqUri(unpooledRaw)
                : pooled.withoutPoolerSuffix();

        Map<String, Object> props = new LinkedHashMap<>();
        props.put("spring.datasource.url", pooled.toJdbcUrl(pooled.isPoolerHost()));
        props.put("spring.datasource.driver-class-name", "org.postgresql.Driver");
        if (pooled.username() != null) {
            props.put("spring.datasource.username", pooled.username());
        }
        if (pooled.password() != null) {
            props.put("spring.datasource.password", pooled.password());
        }

        props.put("spring.flyway.url", direct.toJdbcUrl(false));
        if (direct.username() != null) {
            props.put("spring.flyway.user", direct.username());
        }
        if (direct.password() != null) {
            props.put("spring.flyway.password", direct.password());
        }

        environment.getPropertySources().addFirst(new MapPropertySource(PROPERTY_SOURCE_NAME, props));
    }

    static ParsedPgUri parseLibpqUri(String rawUri) {
        String normalized = rawUri.startsWith("postgres://")
                ? "postgresql://" + rawUri.substring("postgres://".length())
                : rawUri;
        URI uri = URI.create(normalized);

        String username = null;
        String password = null;
        String userInfo = uri.getRawUserInfo();
        if (userInfo != null && !userInfo.isEmpty()) {
            int colonIdx = userInfo.indexOf(':');
            if (colonIdx >= 0) {
                username = URLDecoder.decode(userInfo.substring(0, colonIdx), StandardCharsets.UTF_8);
                password = URLDecoder.decode(userInfo.substring(colonIdx + 1), StandardCharsets.UTF_8);
            } else {
                username = URLDecoder.decode(userInfo, StandardCharsets.UTF_8);
            }
        }

        String host = uri.getHost();
        int port = uri.getPort();
        String path = uri.getPath() != null ? uri.getPath() : "/neondb";
        String query = uri.getRawQuery();

        return new ParsedPgUri(host, port, path, query, username, password);
    }

    record ParsedPgUri(
            String host,
            int port,
            String path,
            String query,
            String username,
            String password
    ) {
        boolean isPoolerHost() {
            return host != null && host.contains("-pooler.");
        }

        ParsedPgUri withoutPoolerSuffix() {
            if (!isPoolerHost()) {
                return this;
            }
            return new ParsedPgUri(
                    host.replace("-pooler.", "."),
                    port,
                    path,
                    query,
                    username,
                    password
            );
        }

        String toJdbcUrl(boolean disablePreparedStatementsForPooler) {
            StringBuilder sb = new StringBuilder("jdbc:postgresql://").append(host);
            if (port > 0) {
                sb.append(':').append(port);
            }
            sb.append(path);

            String effectiveQuery = filterQueryParams(query, disablePreparedStatementsForPooler);
            if (!effectiveQuery.isEmpty()) {
                sb.append('?').append(effectiveQuery);
            }
            return sb.toString();
        }

        private String filterQueryParams(String rawQuery, boolean disablePreparedStatementsForPooler) {
            StringBuilder out = new StringBuilder();
            boolean hasSslMode = false;
            boolean hasPrepareThreshold = false;

            if (rawQuery != null && !rawQuery.isBlank()) {
                for (String pair : rawQuery.split("&")) {
                    if (pair.isEmpty()) continue;
                    String key = pair.split("=", 2)[0];
                    // channel_binding is a libpq parameter; pgjdbc manages SCRAM channel binding automatically
                    if ("channel_binding".equalsIgnoreCase(key)) {
                        continue;
                    }
                    if ("sslmode".equalsIgnoreCase(key)) {
                        hasSslMode = true;
                    }
                    if ("prepareThreshold".equalsIgnoreCase(key)) {
                        hasPrepareThreshold = true;
                    }
                    if (!out.isEmpty()) out.append('&');
                    out.append(pair);
                }
            }

            if (!hasSslMode) {
                if (!out.isEmpty()) out.append('&');
                out.append("sslmode=require");
            }
            if (disablePreparedStatementsForPooler && !hasPrepareThreshold) {
                if (!out.isEmpty()) out.append('&');
                out.append("prepareThreshold=0");
            }
            return out.toString();
        }
    }
}
