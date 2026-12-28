package com.jobautomation.service.impl;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;

import com.jobautomation.dto.Contact;
import com.jobautomation.service.ContactService;
import com.jobautomation.service.QuotaService;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Hunter.io domain search. Optional: it needs the HUNTER_API_KEY environment variable. */
@Service
public class ContactServiceImpl implements ContactService {

    private static final Logger LOG = LoggerFactory.getLogger(ContactServiceImpl.class);

    private final QuotaService quota;
    private final JsonMapper json;
    private final String url;
    private final String key;
    private final int daily;
    private final int monthly;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();

    ContactServiceImpl(QuotaService quota, JsonMapper json, @Value("${app.hunter.url}") String url,
            @Value("${app.hunter.key}") String key, @Value("${app.hunter.limit.day}") int daily,
            @Value("${app.hunter.limit.month}") int monthly) {
        this.quota = quota;
        this.json = json;
        this.url = url;
        this.key = key;
        this.daily = daily;
        this.monthly = monthly;
    }

    @Override
    public List<Contact> find(String domain) {
        if (key.isBlank() || domain.isBlank()) {
            return List.of();
        }
        if (!quota.tryUse("hunter", daily, monthly)) {
            LOG.info("no contacts for {}: the Hunter limit is used up", domain);
            return List.of();
        }
        try {
            // The domain is already checked (letters, digits, dots, dashes), so it is safe in the address.
            HttpResponse<String> response = http.send(HttpRequest.newBuilder(
                    URI.create(url + "?department=it&limit=10&domain=" + domain))
                    .header("X-API-KEY", key).timeout(Duration.ofSeconds(30)).build(),
                    HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                LOG.warn("Hunter returned {}", response.statusCode());
                return List.of();
            }
            return json.readTree(response.body()).path("data").path("emails").valueStream()
                    .filter(e -> "personal".equals(e.path("type").asString("")))
                    .map(ContactServiceImpl::contact)
                    .filter(c -> !c.name().isBlank() && !c.email().isBlank())
                    .limit(3).toList();
        } catch (IOException | RuntimeException e) {
            LOG.warn("no contacts for {}: {}", domain, e.getMessage());
            return List.of();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return List.of();
        }
    }

    private static Contact contact(JsonNode e) {
        String name = (e.path("first_name").asString("") + " " + e.path("last_name").asString("")).strip();
        return new Contact(name, e.path("position").asString(""), e.path("value").asString(""));
    }
}
