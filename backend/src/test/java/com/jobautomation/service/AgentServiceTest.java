package com.jobautomation.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import com.jobautomation.dto.Question;
import com.jobautomation.entity.Job;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@SpringBootTest
class AgentServiceTest {

    static final List<Question> QUESTIONS = List.of(new Question("q1", "Need a visa?", true, "select", List.of("Yes", "No")));

    @Autowired AgentService agent;
    @MockitoBean ClaudeService claude;

    private final Job job = Job.pasted("https://example.com/job", "example");

    @Test
    void asksAgainWhenADropdownAnswerIsMadeUp() {
        when(claude.ask(anyString(), anyString()))
                .thenReturn("[{\"id\":\"q1\",\"answer\":\"Maybe\",\"source\":\"generated\"}]")
                .thenReturn("Here you go: [{\"id\":\"q1\",\"answer\":\"No\",\"source\":\"profile\"}]\n\nSkipped: [nothing].");
        assertThat(agent.answer(job, QUESTIONS)).singleElement().satisfies(a -> assertThat(a.answer()).isEqualTo("No"));
        verify(claude, times(2)).ask(anyString(), anyString());
    }

    @Test
    void givesUpAfterTwoBadReplies() {
        when(claude.ask(anyString(), anyString())).thenReturn("not json");
        assertThatThrownBy(() -> agent.answer(job, QUESTIONS)).hasMessageContaining("invalid output");
    }
}
