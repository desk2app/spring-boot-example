package com.example.desk2app;

import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.Map;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

@Service
public class Desk2App {

    private static final ParameterizedTypeReference<Map<String, Object>> JSON = new ParameterizedTypeReference<>() {};
    private static final JsonMapper MAPPER = JsonMapper.builder().build(); // Jackson 3, included in Spring Boot 4

    private final RestClient http;
    private final String webhookSecret;

    public Desk2App(@Value("${desk2app.api-key}") String apiKey,
                    @Value("${desk2app.api-url:https://desk2app.digeo.nl}") String apiUrl,
                    @Value("${desk2app.webhook-secret:}") String webhookSecret) {
        // java.net.http client: unlike HttpURLConnection it keeps the error body of a 401 readable
        var requestFactory = new JdkClientHttpRequestFactory(HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build());
        requestFactory.setReadTimeout(Duration.ofSeconds(10));
        this.http = RestClient.builder()
                .baseUrl(apiUrl)
                .requestFactory(requestFactory)
                .defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer " + apiKey)
                .defaultStatusHandler(HttpStatusCode::isError, (request, response) -> {
                    // desk2app errors look like {"error":{"code":"invalid_deep_link","message":"..."}}
                    String code = "http_error";
                    try {
                        code = MAPPER.readTree(response.getBody()).path("error").path("code").asString("http_error");
                    } catch (RuntimeException ignored) {
                        // not JSON: keep http_error
                    }
                    throw new Desk2AppException(response.getStatusCode().value(), code);
                })
                .build();
        this.webhookSecret = webhookSecret;
    }

    private Map<String, Object> post(String path, Map<String, ?> payload) {
        return http.post().uri(path).contentType(MediaType.APPLICATION_JSON).body(payload).retrieve().body(JSON);
    }

    public Map<String, Object> createPairing(String userId, String displayName) {
        return post("/v1/pairing-tokens", Map.of("userId", userId, "displayName", displayName));
    }

    public Map<String, Object> sendNotification(Map<String, ?> fields) {
        return post("/v1/notifications", fields);
    }

    public Map<String, Object> requestApproval(Map<String, ?> fields) {
        return post("/v1/approvals", fields);
    }

    public Map<String, Object> getApproval(String id) {
        return http.get().uri("/v1/approvals/{id}", id).retrieve().body(JSON);
    }

    /** Verify the desk2app-signature header: t=<unix>,v1=<hex HMAC-SHA256 of "<t>.<raw body>">. */
    public Map<String, Object> verifyWebhook(String raw, String header) {
        Map<String, String> parts = new HashMap<>();
        for (String part : (header == null ? "" : header).split(",")) {
            String[] kv = part.trim().split("=", 2);
            if (kv.length == 2) parts.put(kv[0], kv[1]);
        }
        long t;
        try {
            t = Long.parseLong(parts.getOrDefault("t", "0"));
        } catch (NumberFormatException e) {
            t = 0;
        }
        if (t == 0 || Math.abs(Instant.now().getEpochSecond() - t) > 300) {
            throw new IllegalArgumentException("stale or missing timestamp");
        }
        byte[] expected;
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(webhookSecret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            expected = HexFormat.of().formatHex(mac.doFinal((t + "." + raw).getBytes(StandardCharsets.UTF_8))).getBytes(StandardCharsets.UTF_8);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
        if (!MessageDigest.isEqual(expected, parts.getOrDefault("v1", "").getBytes(StandardCharsets.UTF_8))) {
            throw new IllegalArgumentException("bad signature");
        }
        return MAPPER.readValue(raw, new TypeReference<Map<String, Object>>() {});
    }
}
