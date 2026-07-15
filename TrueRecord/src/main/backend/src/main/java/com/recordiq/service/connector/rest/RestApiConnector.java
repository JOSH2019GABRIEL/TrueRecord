package com.recordiq.service.connector.rest;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.recordiq.domain.enums.ConnectorType;
import com.recordiq.exception.ConnectorException;
import com.recordiq.service.connector.ConnectorDownloadResult;
import com.recordiq.service.connector.ConnectorPreviewResult;
import com.recordiq.service.connector.ConnectorPushRequest;
import com.recordiq.service.connector.ConnectorTestResult;
import com.recordiq.service.connector.DataConnector;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Generic connector for any REST API returning JSON (Spec Section 6, Module 4).
 * MVP scope, intentionally: single GET request per operation, no pagination, no
 * OAuth flows (only static bearer/basic/api-key auth). Kobo/CommCare/ODK
 * connectors will likely wrap this same request-building logic once their
 * pagination and auth quirks are known, rather than duplicating it - worth
 * revisiting as a shared base class at that point.
 */
@Component
public class RestApiConnector implements DataConnector {

    private static final ObjectMapper MAPPER = new ObjectMapper();

//    private final HttpClient httpClient = HttpClient.newHttpClient();

    // RestApiConnector.java
    private final HttpClient httpClient = HttpClient.newBuilder()
            .followRedirects(HttpClient.Redirect.NORMAL)   // don't fail silently on 301/302/307/308
            .version(HttpClient.Version.HTTP_1_1)           // many APIs/load balancers mishandle HTTP/2 ALPN negotiation
            .connectTimeout(Duration.ofSeconds(10))         // separate from the per-request read timeout below
            .build();
    private final int defaultTimeoutSeconds;

    public RestApiConnector(@Value("${recordiq.connectors.http-timeout-seconds:30}") int defaultTimeoutSeconds) {
        this.defaultTimeoutSeconds = defaultTimeoutSeconds;
    }

    @Override
    public ConnectorType getType() {
        return ConnectorType.REST_API;
    }

    @Override
    public ConnectorTestResult testConnection(String configJson, String credentialsJson) {
        RestApiConnectorConfig config = parseConfig(configJson);
        RestApiCredentials credentials = parseCredentials(credentialsJson);

        String path = config.previewPath() != null ? config.previewPath() : "";
        try {
            HttpResponse<String> response = executeGet(config, credentials, path);
            if (response.statusCode() >= 200 && response.statusCode() < 300) {
                return new ConnectorTestResult(true, "Connected successfully (HTTP " + response.statusCode() + ")");
            }
            return new ConnectorTestResult(false,
                    "Endpoint responded with HTTP " + response.statusCode() + ": " + truncate(response.body()));
        } catch (Exception e) {
            return new ConnectorTestResult(false, "Connection failed: " + e.getMessage());
        }
    }

    @Override
    public ConnectorPreviewResult preview(String configJson, String credentialsJson, int maxRows) {
        RestApiConnectorConfig config = parseConfig(configJson);
        RestApiCredentials credentials = parseCredentials(credentialsJson);

        String path = config.previewPath() != null ? config.previewPath() : config.downloadPath();
        JsonNode records = fetchRecordsArray(config, credentials, path);

        List<String> headers = extractHeaders(records);
        List<List<String>> rows = new ArrayList<>();
        int count = 0;
        Iterator<JsonNode> it = records.elements();
        while (it.hasNext() && count < maxRows) {
            rows.add(rowFor(headers, it.next()));
            count++;
        }
        return new ConnectorPreviewResult(headers, rows, (long) records.size());
    }

    @Override
    public ConnectorDownloadResult download(String configJson, String credentialsJson) {
        RestApiConnectorConfig config = parseConfig(configJson);
        RestApiCredentials credentials = parseCredentials(credentialsJson);

        if (config.downloadPath() == null) {
            throw new ConnectorException("This connector has no downloadPath configured");
        }

        JsonNode records = fetchRecordsArray(config, credentials, config.downloadPath());
        List<String> headers = extractHeaders(records);
        List<List<String>> rows = new ArrayList<>();
        records.forEach(node -> rows.add(rowFor(headers, node)));

        return new ConnectorDownloadResult(headers, rows, StandardCharsets.UTF_8.name());
    }

    @Override
    public void push(String configJson, String credentialsJson, ConnectorPushRequest request) {
        RestApiConnectorConfig config = parseConfig(configJson);
        RestApiCredentials credentials = parseCredentials(credentialsJson);

        if (config.pushPath() == null) {
            throw new ConnectorException("This connector has no pushPath configured - push is not supported");
        }

        List<Map<String, String>> payload = new ArrayList<>();
        for (List<String> row : request.rows()) {
            Map<String, String> obj = new java.util.LinkedHashMap<>();
            for (int i = 0; i < request.headers().size() && i < row.size(); i++) {
                obj.put(request.headers().get(i), row.get(i));
            }
            payload.add(obj);
        }

        try {
            String body = MAPPER.writeValueAsString(payload);
            HttpRequest.Builder builder = baseRequestBuilder(config, config.pushPath())
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8));
            applyAuth(builder, credentials);

            HttpResponse<String> response = httpClient.send(builder.build(), HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new ConnectorException(
                        "Push failed with HTTP " + response.statusCode() + ": " + truncate(response.body()));
            }
        } catch (ConnectorException e) {
            throw e;
        } catch (Exception e) {
            throw new ConnectorException("Push request failed: " + e.getMessage(), e);
        }
    }

    @Override
    public void disconnect(String configJson, String credentialsJson) {
        // Stateless: static credentials, no session/token to release.
    }

    // --- internals -----------------------------------------------------------------

    private JsonNode fetchRecordsArray(RestApiConnectorConfig config, RestApiCredentials credentials, String path) {
        try {
            HttpResponse<String> response = executeGet(config, credentials, path);
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new ConnectorException(
                        "Endpoint responded with HTTP " + response.statusCode() + ": " + truncate(response.body()));
            }
            JsonNode root = MAPPER.readTree(response.body());
            JsonNode records = navigateDataPath(root, config.dataPath());
            if (!records.isArray()) {
                throw new ConnectorException(
                        "Expected a JSON array at dataPath '" + config.dataPath() + "' but found: " + records.getNodeType());
            }
            return records;
        } catch (ConnectorException e) {
            throw e;
        } catch (Exception e) {
            throw new ConnectorException("Failed to fetch data: " + e.getMessage(), e);
        }
    }

    private JsonNode navigateDataPath(JsonNode root, String dataPath) {
        if (dataPath == null || dataPath.isBlank()) {
            return root;
        }
        JsonNode current = root;
        for (String segment : dataPath.split("\\.")) {
            if (current == null || current.isMissingNode()) {
                throw new ConnectorException("dataPath '" + dataPath + "' does not exist in the response");
            }
            current = current.get(segment);
        }
        if (current == null) {
            throw new ConnectorException("dataPath '" + dataPath + "' does not exist in the response");
        }
        return current;
    }

    private List<String> extractHeaders(JsonNode records) {
        // MVP: headers = keys of the first object, in encounter order. Records with
        // differing shapes will have missing fields padded as blank in rowFor(). A
        // union-of-all-keys pass is a reasonable upgrade once real feeds show varied shapes.
        Set<String> headers = new LinkedHashSet<>();
        if (records.size() > 0) {
            records.get(0).fieldNames().forEachRemaining(headers::add);
        }
        return new ArrayList<>(headers);
    }

    private List<String> rowFor(List<String> headers, JsonNode node) {
        List<String> row = new ArrayList<>(headers.size());
        for (String header : headers) {
            JsonNode value = node.get(header);
            row.add(value == null || value.isNull() ? null : value.asText());
        }
        return row;
    }

    private HttpResponse<String> executeGet(RestApiConnectorConfig config, RestApiCredentials credentials, String path)
            throws Exception {
        HttpRequest.Builder builder = baseRequestBuilder(config, path).GET();
        applyAuth(builder, credentials);
        return httpClient.send(builder.build(), HttpResponse.BodyHandlers.ofString());
    }

    private HttpRequest.Builder baseRequestBuilder(RestApiConnectorConfig config, String path) {
        String url = joinUrl(config.baseUrl(), path);
        int timeout = config.timeoutSeconds() != null ? config.timeoutSeconds() : defaultTimeoutSeconds;

        HttpRequest.Builder builder = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .header("User-Agent", "RecordIQ-Connector/1.0")
                .timeout(Duration.ofSeconds(timeout));

        if (config.staticHeaders() != null) {
            config.staticHeaders().forEach(builder::header);
        }
        return builder;
    }

    private void applyAuth(HttpRequest.Builder builder, RestApiCredentials credentials) {
        switch (credentials.authType()) {
            case NONE -> { /* no-op */ }
            case BASIC -> {
                String raw = credentials.username() + ":" + credentials.password();
                String encoded = Base64.getEncoder().encodeToString(raw.getBytes(StandardCharsets.UTF_8));
                builder.header("Authorization", "Basic " + encoded);
            }
            case BEARER -> builder.header("Authorization", "Bearer " + credentials.bearerToken());
            case API_KEY_HEADER -> builder.header(credentials.apiKeyHeaderName(), credentials.apiKeyValue());
        }
    }

    private String joinUrl(String baseUrl, String path) {
        if (path == null || path.isBlank()) {
            return baseUrl;
        }
        String base = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
        String suffix = path.startsWith("/") ? path : "/" + path;
        return base + suffix;
    }

    private RestApiConnectorConfig parseConfig(String configJson) {
        try {
            return MAPPER.readValue(configJson, RestApiConnectorConfig.class);
        } catch (Exception e) {
            throw new ConnectorException("Invalid REST API connector configuration: " + e.getMessage(), e);
        }
    }

    private RestApiCredentials parseCredentials(String credentialsJson) {
        try {
            return MAPPER.readValue(credentialsJson, RestApiCredentials.class);
        } catch (Exception e) {
            throw new ConnectorException("Invalid REST API connector credentials: " + e.getMessage(), e);
        }
    }

    private String truncate(String body) {
        if (body == null) return "";
        return body.length() > 500 ? body.substring(0, 500) + "..." : body;
    }
}