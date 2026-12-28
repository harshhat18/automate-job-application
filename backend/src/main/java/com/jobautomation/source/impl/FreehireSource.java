package com.jobautomation.source.impl;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import com.jobautomation.dto.FoundJob;
import com.jobautomation.dto.Query;
import com.jobautomation.dto.SearchCriteria;
import com.jobautomation.service.QuotaService;
import com.jobautomation.source.JobSource;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** freehire.me's public search (free for personal use). Only the search words are sent. */
@Component
@Order(2)
public class FreehireSource implements JobSource {

    private static final String AGENT = "job-automation/1.0";

    private final QuotaService quota;
    private final JsonMapper json;
    private final String url;
    private final int limit;
    // Redirects are not followed: we want the address a link points to, without visiting it.
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10))
            .followRedirects(HttpClient.Redirect.NEVER).build();

    FreehireSource(QuotaService quota, JsonMapper json, @Value("${app.search.freehire-url}") String url,
            @Value("${app.search.limit.freehire}") int limit) {
        this.quota = quota;
        this.json = json;
        this.url = url;
        this.limit = limit;
    }

    @Override
    public String name() {
        return "freehire";
    }

    @Override
    public List<FoundJob> search(SearchCriteria criteria) {
        List<FoundJob> found = new ArrayList<>();
        for (Query query : criteria.queries()) {
            if (!quota.tryUse("freehire", limit)) {
                criteria.problems().add("freehire: today's limit is used up");
                break;
            }
            try {
                HttpResponse<String> response = get(url + "?countries=in&limit=50&description_format=text&q="
                        + URLEncoder.encode(query.term() + " " + query.location(), StandardCharsets.UTF_8));
                if (response.statusCode() != 200) {
                    criteria.problems().add("freehire: HTTP " + response.statusCode());
                    break;
                }
                for (JsonNode j : json.readTree(response.body()).path("data")) {
                    String title = j.path("title").asString("");
                    String location = j.path("location").asString("");
                    if (criteria.filter().passes(title, location)) {
                        found.add(new FoundJob(title, j.path("company").asString(""), location, link(j),
                                j.path("description").asString(""), "freehire"));
                    }
                }
            } catch (IOException | RuntimeException e) {
                criteria.problems().add("freehire: " + e.getMessage());
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
        }
        return found;
    }

    // apply_url is a freehire redirect; its target is the real posting.
    private String link(JsonNode job) throws InterruptedException {
        String direct = job.path("url").asString("");
        if (!direct.isBlank()) {
            return direct;
        }
        String page = "https://freehire.me/jobs/" + job.path("public_slug").asString("");
        try {
            return get(job.path("apply_url").asString(page)).headers().firstValue("location")
                    .filter(l -> l.startsWith("http")).orElse(page);
        } catch (IOException | IllegalArgumentException e) {
            return page;
        }
    }

    private HttpResponse<String> get(String address) throws IOException, InterruptedException {
        return http.send(HttpRequest.newBuilder(URI.create(address)).header("User-Agent", AGENT).timeout(Duration.ofSeconds(30)).build(),
                HttpResponse.BodyHandlers.ofString());
    }
}
