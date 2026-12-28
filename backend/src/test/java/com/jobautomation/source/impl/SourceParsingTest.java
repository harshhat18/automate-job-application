package com.jobautomation.source.impl;

import static org.assertj.core.api.Assertions.assertThat;

import com.jobautomation.dto.FoundJob;
import com.jobautomation.dto.JobFilter;
import com.jobautomation.dto.Query;

import org.junit.jupiter.api.Test;

import tools.jackson.databind.json.JsonMapper;

class SourceParsingTest {

    private final JsonMapper json = JsonMapper.builder().build();

    @Test
    void eachBoardAndJobSpyNameTheirFieldsDifferently() {
        assertThat(BoardSource.parse("greenhouse", "Acme", json.readTree(
                "{\"jobs\":[{\"title\":\"Dev\",\"location\":{\"name\":\"Pune\"},\"absolute_url\":\"https://x/1\",\"content\":\"&lt;p&gt;Hi &amp;amp; bye&lt;/p&gt;\"}]}")))
                .containsExactly(new FoundJob("Dev", "Acme", "Pune", "https://x/1", "Hi & bye", "greenhouse"));
        assertThat(BoardSource.parse("lever", "Acme", json.readTree(
                "[{\"text\":\"Dev\",\"categories\":{\"location\":\"Pune\"},\"applyUrl\":\"https://x/2\",\"descriptionPlain\":\"Hi\"}]")))
                .extracting(FoundJob::url).containsExactly("https://x/2");
        assertThat(JobSpySource.parse("indeed", json.readTree("{\"title\":\"Dev\",\"company\":\"Acme\",\"job_url\":\"https://x/3\"}")).url())
                .isEqualTo("https://x/3");
    }

    @Test
    void filtersKnowBothSpellingsOfBengaluru() {
        JobFilter filter = JobFilter.of("bengaluru", "", "senior");
        assertThat(filter.passes("Developer", "Bangalore, India")).isTrue();
        assertThat(filter.passes("Senior Developer", "Bengaluru")).isFalse();
        JobFilter words = JobFilter.of("", "react, api", "hr, lead");
        assertThat(words.passes("Reactjs Developer, Chrome team, Leading Co", "")).isTrue();
        assertThat(words.passes("Capital Analyst", "")).isFalse();
        assertThat(words.passes("React Lead", "")).isFalse();
        assertThat(Query.of("--java developer in pune", "bengaluru")).isEqualTo(new Query("java developer", "pune"));
    }
}
