package com.recordiq.service.connector.database;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.recordiq.domain.enums.ConnectorType;
import com.recordiq.dto.TableInfo;
import com.recordiq.exception.ConnectorException;
import com.recordiq.service.connector.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import com.recordiq.dto.TableColumn;
import java.sql.*;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Generic JDBC connector - points at any database with a driver on the
 * classpath (Postgres is bundled; MySQL/MariaDB/SQL Server need their driver
 * added as a dependency, see pom.xml note). Deliberately READ-ONLY: only
 * SELECT statements are accepted, enforced in requireSelectOnly() below, since
 * the query itself is user-authored config rather than end-user input - this
 * connector must never become a route to arbitrary writes/deletes against a
 * customer's database.
 * <p>
 * Each call opens and closes its own Connection - no pooling, matching the
 * stateless design of RestApiConnector. For a connector hit repeatedly (test,
 * preview, then download) this is wasteful but simple and safe; worth
 * revisiting with a pooled DataSource per Connector if usage grows.
 */
@Component
public class DatabaseConnector implements DataConnector {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private final int defaultTimeoutSeconds;

    public DatabaseConnector(@Value("${recordiq.connectors.db-query-timeout-seconds:30}") int defaultTimeoutSeconds) {
        this.defaultTimeoutSeconds = defaultTimeoutSeconds;
    }

    @Override
    public ConnectorType getType() {
        return ConnectorType.DATABASE;
    }

    @Override
    public ConnectorTestResult testConnection(String configJson, String credentialsJson) {
        DatabaseConnectorConfig config = parseConfig(configJson);
        DatabaseCredentials credentials = parseCredentials(credentialsJson);
        try (Connection ignored = openConnection(config, credentials)) {
            return new ConnectorTestResult(true, "Connected successfully");
        } catch (Exception e) {
            return new ConnectorTestResult(false, "Connection failed: " + e.getClass().getSimpleName() + " - " + e.getMessage());
        }
    }

    @Override
    public ConnectorPreviewResult preview(String configJson, String credentialsJson, int maxRows) {
        DatabaseConnectorConfig config = parseConfig(configJson);
        DatabaseCredentials credentials = parseCredentials(credentialsJson);
        String query = requireSelectOnly(config.previewQuery());

        try (Connection conn = openConnection(config, credentials);
             Statement stmt = conn.createStatement()) {
            stmt.setQueryTimeout(timeoutSeconds(config));
            try (ResultSet rs = stmt.executeQuery(query)) {
                List<String> headers = extractHeaders(rs.getMetaData());
                List<List<String>> rows = new ArrayList<>();
                int count = 0;
                while (rs.next() && count < maxRows) {
                    rows.add(readRow(rs, headers.size()));
                    count++;
                }
                boolean hasMore = rs.next(); // peek one row past maxRows, cheap way to know if truncated
                return new ConnectorPreviewResult(headers, rows, hasMore ? null : (long) rows.size());
            }
        } catch (ConnectorException e) {
            throw e;
        } catch (Exception e) {
            throw new ConnectorException("Query failed: " + e.getClass().getSimpleName() + " - " + e.getMessage(), e);
        }
    }

    @Override
    public ConnectorDownloadResult download(String configJson, String credentialsJson) {
        DatabaseConnectorConfig config = parseConfig(configJson);
        DatabaseCredentials credentials = parseCredentials(credentialsJson);
        String query = requireSelectOnly(config.downloadQuery());

        try (Connection conn = openConnection(config, credentials);
             Statement stmt = conn.createStatement()) {
            stmt.setQueryTimeout(timeoutSeconds(config));
            try (ResultSet rs = stmt.executeQuery(query)) {
                List<String> headers = extractHeaders(rs.getMetaData());
                List<List<String>> rows = new ArrayList<>();
                while (rs.next()) {
                    rows.add(readRow(rs, headers.size()));
                }
                return new ConnectorDownloadResult(headers, rows, "UTF-8");
            }
        } catch (ConnectorException e) {
            throw e;
        } catch (Exception e) {
            throw new ConnectorException("Query failed: " + e.getClass().getSimpleName() + " - " + e.getMessage(), e);
        }
    }

    @Override
    public void push(String configJson, String credentialsJson, ConnectorPushRequest request) {
        throw new ConnectorException("Database connector does not support push yet - it is read-only by design.");
    }

    @Override
    public void disconnect(String configJson, String credentialsJson) {
        // Stateless: each call opens/closes its own Connection, nothing to release.
    }

    // --- internals -------------------------------------------------------------

    private Connection openConnection(DatabaseConnectorConfig config, DatabaseCredentials credentials) throws SQLException {
        if (config.jdbcUrl() == null || config.jdbcUrl().isBlank()) {
            throw new ConnectorException("jdbcUrl is required");
        }
        if (config.driverClassName() != null && !config.driverClassName().isBlank()) {
            try {
                Class.forName(config.driverClassName());
            } catch (ClassNotFoundException e) {
                throw new ConnectorException("JDBC driver '" + config.driverClassName()
                        + "' is not on the classpath. Add its dependency to the backend and redeploy.", e);
            }
        }
        DriverManager.setLoginTimeout(timeoutSeconds(config));
        return DriverManager.getConnection(config.jdbcUrl(), credentials.username(), credentials.password());
    }

    /** Refuses anything that isn't a read query - this connector must never be a write/delete path. */
    private String requireSelectOnly(String query) {
        if (query == null || query.isBlank()) {
            throw new ConnectorException("A query is required");
        }
        String trimmed = query.trim();
        String firstWord = trimmed.split("\\s+", 2)[0].toUpperCase();
        if (!firstWord.equals("SELECT") && !firstWord.equals("WITH")) {
            throw new ConnectorException("Only SELECT queries are allowed through this connector. "
                    + "Got a statement starting with '" + firstWord + "'.");
        }
        if (trimmed.contains(";") && trimmed.indexOf(';') != trimmed.length() - 1) {
            throw new ConnectorException("Multiple statements are not allowed - provide a single SELECT query.");
        }
        return trimmed;
    }

    private List<String> extractHeaders(ResultSetMetaData meta) throws SQLException {
        Set<String> headers = new LinkedHashSet<>();
        for (int i = 1; i <= meta.getColumnCount(); i++) {
            headers.add(meta.getColumnLabel(i));
        }
        return new ArrayList<>(headers);
    }

    private List<String> readRow(ResultSet rs, int columnCount) throws SQLException {
        List<String> row = new ArrayList<>(columnCount);
        for (int i = 1; i <= columnCount; i++) {
            Object value = rs.getObject(i);
            row.add(value == null ? null : value.toString());
        }
        return row;
    }

    private int timeoutSeconds(DatabaseConnectorConfig config) {
        return config.queryTimeoutSeconds() != null ? config.queryTimeoutSeconds() : defaultTimeoutSeconds;
    }

    private DatabaseConnectorConfig parseConfig(String configJson) {
        try {
            return MAPPER.readValue(configJson, DatabaseConnectorConfig.class);
        } catch (Exception e) {
            throw new ConnectorException("Invalid database connector configuration: " + e.getMessage(), e);
        }
    }

    private DatabaseCredentials parseCredentials(String credentialsJson) {
        try {
            return MAPPER.readValue(credentialsJson, DatabaseCredentials.class);
        } catch (Exception e) {
            throw new ConnectorException("Invalid database connector credentials: " + e.getMessage(), e);
        }
    }

    // Add to DatabaseConnector.java

    private static final Set<String> SYSTEM_SCHEMAS = Set.of(
            "pg_catalog", "information_schema", "mysql", "sys", "performance_schema"
    );

    public List<TableInfo> listTables(String jdbcUrl, String driverClassName, String username, String password) {
        if (driverClassName != null && !driverClassName.isBlank()) {
            try {
                Class.forName(driverClassName);
            } catch (ClassNotFoundException e) {
                throw new ConnectorException("JDBC driver '" + driverClassName + "' is not on the classpath.", e);
            }
        }
        if (jdbcUrl == null || jdbcUrl.isBlank()) {
            throw new ConnectorException("jdbcUrl is required");
        }

        try (Connection conn = DriverManager.getConnection(jdbcUrl, username, password)) {
            DatabaseMetaData meta = conn.getMetaData();
            List<TableInfo> tables = new ArrayList<>();

            try (ResultSet rs = meta.getTables(conn.getCatalog(), null, "%", new String[]{"TABLE", "VIEW"})) {
                while (rs.next()) {
                    String schema = rs.getString("TABLE_SCHEM");
                    String tableName = rs.getString("TABLE_NAME");
                    if (schema != null && SYSTEM_SCHEMAS.contains(schema.toLowerCase())) {
                        continue; // hide system catalogs - noise for a "pick your data" step
                    }
                    List<com.recordiq.dto.TableColumn> columns = listColumns(meta, conn.getCatalog(), schema, tableName);
                    tables.add(new TableInfo(schema, tableName, columns, buildSelectAllQuery(schema, tableName)));
                }
            }
            return tables;
        } catch (SQLException e) {
            throw new ConnectorException("Failed to list tables: " + e.getClass().getSimpleName() + " - " + e.getMessage(), e);
        }
    }

    private List<TableColumn> listColumns(DatabaseMetaData meta, String catalog, String schema, String table) throws SQLException {
        List<TableColumn> columns = new ArrayList<>();
        try (ResultSet rs = meta.getColumns(catalog, schema, table, "%")) {
            while (rs.next()) {
                columns.add(new TableColumn(rs.getString("COLUMN_NAME"), rs.getString("TYPE_NAME")));
            }
        }
        return columns;
    }

    /**
     * Builds "schema.table" (or just "table" if schema is null/the engine's
     * default). Deliberately unquoted - covers ordinary lowercase/underscore
     * identifiers, which is the overwhelming majority of real tables. Names with
     * spaces, mixed case requiring quoting, or reserved words will need manual
     * editing of the generated query - quoting style (double quotes vs backticks)
     * isn't portable across engines, so we don't guess at it here.
     */
    private String buildSelectAllQuery(String schema, String table) {
        String qualified = (schema != null && !schema.isBlank() && !schema.equalsIgnoreCase("public"))
                ? schema + "." + table
                : table;
        return "SELECT * FROM " + qualified;
    }
}