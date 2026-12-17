package com.cohortprep.trolyonthi.courses;

import com.cohortprep.trolyonthi.common.ImageStorageException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PreDestroy;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import static java.nio.charset.StandardCharsets.UTF_8;

@Component
class CloudinaryImageClient {
    private final boolean enabled;
    private final String cloud;
    private final String apiKey;
    private final String secret;
    private final ObjectMapper mapper;
    private final HttpClient http;

    @Autowired
    CloudinaryImageClient(@Value("${app.cloudinary.enabled}") boolean enabled,
                          @Value("${app.cloudinary.cloud-name}") String cloud,
                          @Value("${app.cloudinary.api-key}") String apiKey,
                          @Value("${app.cloudinary.api-secret}") String secret, ObjectMapper mapper) {
        this(enabled, cloud, apiKey, secret, mapper, HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5)).followRedirects(HttpClient.Redirect.NEVER).build());
    }

    CloudinaryImageClient(boolean enabled, String cloud, String apiKey, String secret,
                          ObjectMapper mapper, HttpClient http) {
        if (enabled && (!cloud.matches("[a-zA-Z0-9_-]{1,100}") || apiKey.isBlank() || secret.isBlank())) {
            throw new IllegalStateException("Thiếu hoặc sai cấu hình Cloudinary. Kiểm tra APP_CLOUDINARY_*.");
        }
        this.enabled = enabled;
        this.cloud = cloud;
        this.apiKey = apiKey;
        this.secret = secret;
        this.mapper = mapper;
        this.http = http;
    }

    boolean enabled() { return enabled; }

    String location() { return "cloudinary/" + cloud; }

    void put(String key, byte[] bytes, String type) {
        checkKey(key);
        var params = new TreeMap<>(Map.of("public_id", key, "type", "authenticated", "overwrite", "false"));
        JsonNode result = post("upload", params, bytes, type);
        if (!key.equals(result.path("public_id").asText())
                || !"authenticated".equals(result.path("type").asText())
                || result.path("bytes").asLong(-1) != bytes.length) {
            throw new ImageStorageException();
        }
    }

    byte[] get(String key) {
        checkKey(key);
        // Sign only the original asset path. Never expose this URL to the browser.
        String signature = Base64.getUrlEncoder().withoutPadding().encodeToString(digest(key)).substring(0, 8);
        URI uri = URI.create("https://res.cloudinary.com/" + cloud + "/image/authenticated/s--"
                + signature + "--/" + key);
        return send(HttpRequest.newBuilder(uri).GET());
    }

    void delete(String key) {
        checkKey(key);
        var params = new TreeMap<>(Map.of("public_id", key, "type", "authenticated", "invalidate", "true"));
        String result = post("destroy", params, null, null).path("result").asText();
        if (!"ok".equals(result) && !"not found".equals(result)) throw new ImageStorageException();
    }

    private void checkKey(String key) {
        if (!enabled || !key.matches("lectures/[a-f0-9-]{36}")) throw new ImageStorageException();
    }

    private JsonNode post(String action, TreeMap<String, String> params, byte[] file, String type) {
        params.put("timestamp", Long.toString(Instant.now().getEpochSecond()));
        // Cloudinary signs sorted raw values before form encoding, excluding file and api_key.
        String canonical = params.entrySet().stream()
                .map(e -> e.getKey() + "=" + e.getValue()).collect(Collectors.joining("&"));
        params.put("signature", HexFormat.of().formatHex(digest(canonical)));
        params.put("api_key", apiKey);
        String boundary = "CohortPrep-" + UUID.randomUUID();
        StringBuilder fields = new StringBuilder();
        params.forEach((name, value) -> fields.append("--").append(boundary)
                .append("\r\nContent-Disposition: form-data; name=\"").append(name)
                .append("\"\r\n\r\n").append(value).append("\r\n"));
        if (file != null) {
            fields.append("--").append(boundary)
                    .append("\r\nContent-Disposition: form-data; name=\"file\"; filename=\"lecture\"\r\n")
                    .append("Content-Type: ").append(type).append("\r\n\r\n");
        }
        var body = HttpRequest.BodyPublishers.concat(
                HttpRequest.BodyPublishers.ofString(fields.toString()),
                file == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofByteArray(file),
                HttpRequest.BodyPublishers.ofString((file == null ? "" : "\r\n") + "--" + boundary + "--\r\n"));
        URI uri = URI.create("https://api.cloudinary.com/v1_1/" + cloud + "/image/" + action);
        byte[] response = send(HttpRequest.newBuilder(uri)
                .header("Content-Type", "multipart/form-data; boundary=" + boundary).POST(body));
        try {
            JsonNode json = mapper.readTree(response);
            if (json == null || !json.isObject()) throw new ImageStorageException();
            return json;
        } catch (IOException ex) {
            throw new ImageStorageException();
        }
    }

    private byte[] digest(String value) {
        try {
            return MessageDigest.getInstance("SHA-256").digest((value + secret).getBytes(UTF_8));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
    }

    private byte[] send(HttpRequest.Builder builder) {
        try {
            var request = builder.timeout(Duration.ofSeconds(30)).build();
            var response = http.send(request, HttpResponse.BodyHandlers.ofByteArray());
            if (response.statusCode() != 200) throw new ImageStorageException();
            return response.body();
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new ImageStorageException();
        } catch (IOException ex) {
            throw new ImageStorageException();
        }
    }

    @PreDestroy
    void close() { http.close(); }
}
