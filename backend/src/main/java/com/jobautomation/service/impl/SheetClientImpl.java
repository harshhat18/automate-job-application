package com.jobautomation.service.impl;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.Signature;
import java.security.spec.PKCS8EncodedKeySpec;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.jobautomation.service.SettingsService;
import com.jobautomation.service.SheetClient;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Signs in with a service account key file, so there is no password and no extra library. */
@Service
public class SheetClientImpl implements SheetClient {

    private static final Pattern ID_IN_LINK = Pattern.compile("/d/([\\w-]+)");

    private final SettingsService settings;
    private final JsonMapper json;
    private final Path keyFile;
    private final String url;
    private final String tokenUrl;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();

    SheetClientImpl(SettingsService settings, JsonMapper json, @Value("${app.data-dir}") String dataDir,
            @Value("${app.sheet.url}") String url, @Value("${app.sheet.token-url}") String tokenUrl) {
        this.settings = settings;
        this.json = json;
        this.keyFile = Path.of(dataDir, "google-service-account.json");
        this.url = url;
        this.tokenUrl = tokenUrl;
    }

    @Override
    public List<List<String>> read() {
        JsonNode reply = call(HttpRequest.newBuilder(URI.create(address() + "/values/"
                + URLEncoder.encode(range("A1:Z5000"), StandardCharsets.UTF_8).replace("+", "%20"))));
        return reply.path("values").valueStream()
                .map(row -> row.valueStream().map(cell -> cell.asString("")).toList()).toList();
    }

    @Override
    public void write(Map<String, String> cells) {
        List<Map<String, Object>> data = cells.entrySet().stream()
                .map(c -> Map.<String, Object>of("range", range(c.getKey()), "values", List.of(List.of(c.getValue()))))
                .toList();
        // RAW: text that came from a job site can never run as a formula.
        String body = json.writeValueAsString(Map.of("valueInputOption", "RAW", "data", data));
        call(HttpRequest.newBuilder(URI.create(address() + "/values:batchUpdate"))
                .header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(body)));
    }

    private String address() {
        String saved = settings.get("sheet_id", "").strip();
        Matcher m = ID_IN_LINK.matcher(saved);
        String id = m.find() ? m.group(1) : saved;
        if (!id.matches("[\\w-]{20,}")) {
            throw new IllegalStateException("no Google Sheet set: put its link in the settings");
        }
        return url + "/" + id;
    }

    private String range(String cells) {
        return "'" + settings.get("sheet_tab", "Sheet1").replace("'", "''") + "'!" + cells;
    }

    private JsonNode call(HttpRequest.Builder request) {
        // shortcut: a new sign-in for each call. Keep the token for 50 minutes if this ever gets slow.
        return send(request.header("Authorization", "Bearer " + token()), "Google Sheets");
    }

    private String token() {
        if (!Files.isRegularFile(keyFile)) {
            throw new IllegalStateException("put your Google service account key in data/google-service-account.json");
        }
        try {
            JsonNode key = json.readTree(Files.readString(keyFile));
            long now = Instant.now().getEpochSecond();
            String unsigned = encode(Map.of("alg", "RS256", "typ", "JWT")) + "." + encode(Map.of(
                    "iss", key.path("client_email").asString(""),
                    "scope", "https://www.googleapis.com/auth/spreadsheets",
                    "aud", "https://oauth2.googleapis.com/token", "iat", now, "exp", now + 3600));
            String pem = key.path("private_key").asString("").replaceAll("-----[A-Z ]+-----|\\s", "");
            Signature signature = Signature.getInstance("SHA256withRSA");
            signature.initSign(KeyFactory.getInstance("RSA")
                    .generatePrivate(new PKCS8EncodedKeySpec(Base64.getDecoder().decode(pem))));
            signature.update(unsigned.getBytes(StandardCharsets.US_ASCII));
            String jwt = unsigned + "." + Base64.getUrlEncoder().withoutPadding().encodeToString(signature.sign());
            // The address comes from our settings, never from the key file.
            return send(HttpRequest.newBuilder(URI.create(tokenUrl))
                    .header("Content-Type", "application/x-www-form-urlencoded")
                    .POST(HttpRequest.BodyPublishers.ofString(
                            "grant_type=urn%3Aietf%3Aparams%3Aoauth%3Agrant-type%3Ajwt-bearer&assertion=" + jwt)),
                    "Google sign-in").path("access_token").asString("");
        } catch (IOException | GeneralSecurityException | IllegalArgumentException e) {
            // The cause is left out on purpose: it could quote the key.
            throw new IllegalStateException("could not read data/google-service-account.json");
        }
    }

    private String encode(Map<String, Object> part) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(json.writeValueAsBytes(part));
    }

    private JsonNode send(HttpRequest.Builder request, String what) {
        try {
            HttpResponse<String> response = http.send(request.timeout(Duration.ofSeconds(30)).build(),
                    HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                throw new IllegalStateException(what + " said HTTP " + response.statusCode()
                        + ". Check the key, and that the sheet is shared with it.");
            }
            return json.readTree(response.body());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(what + " was interrupted", e);
        }
    }
}
