package com.jobautomation.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

@SpringBootTest
@AutoConfigureMockMvc
class ApiTest {

    @Autowired MockMvc mvc;

    private ResultActions send(MockHttpServletRequestBuilder request) throws Exception {
        return mvc.perform(request.header("Host", "localhost:8080"));
    }

    @Test
    void settingsStartWithSafeValuesAndCanBeSaved() throws Exception {
        send(get("/api/settings"))
                .andExpect(jsonPath("$.reviewMode").value("review"))
                .andExpect(jsonPath("$.dryRun").value(true));

        send(put("/api/settings").contentType(MediaType.APPLICATION_JSON).content("""
                {"reviewMode":"auto","scoreThreshold":70,"capAts":5,"dryRun":false,"searchQueries":"java","sheetId":" abc "}"""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.scoreThreshold").value(70))
                .andExpect(jsonPath("$.sheetId").value("abc"));
    }

    @Test
    void badSettingsAreRefused() throws Exception {
        send(put("/api/settings").contentType(MediaType.APPLICATION_JSON).content("""
                {"reviewMode":"yolo","scoreThreshold":500,"capAts":5,"dryRun":true,"searchQueries":"","sheetId":""}"""))
                .andExpect(status().isBadRequest());
    }

    @Test
    void aHalfFilledProfileCannotWipeTheResume() throws Exception {
        String full = """
                {"name":"Asha Test","email":"asha@example.com","phone":"","linkedin":"","github":"","city":"Pune",
                 "preferences":"","resumeMaster":"Java developer","filterLocations":"","filterTitleInclude":"","filterTitleExclude":""}""";
        send(put("/api/profile").contentType(MediaType.APPLICATION_JSON).content(full)).andExpect(status().isOk());

        send(put("/api/profile").contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Asha Test\"}"))
                .andExpect(status().isBadRequest());
        send(get("/api/profile")).andExpect(jsonPath("$.resumeMaster").value("Java developer"));
    }

    @Test
    void anAnswerCanBeAddedButNotBlank() throws Exception {
        send(post("/api/answers").contentType(MediaType.APPLICATION_JSON).content("{\"pattern\":\"Notice period\",\"answer\":\"30 days\"}"))
                .andExpect(status().isCreated());
        send(get("/api/answers")).andExpect(jsonPath("$[0].pattern").value("Notice period"));
        send(post("/api/answers").contentType(MediaType.APPLICATION_JSON).content("{\"pattern\":\"x\",\"answer\":\" \"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void requestsFromOtherSitesAreRefused() throws Exception {
        send(post("/api/tasks/ping").header("Origin", "https://evil.example")).andExpect(status().isForbidden());
        mvc.perform(get("/api/profile").header("Host", "evil.example:8080")).andExpect(status().isForbidden());
        send(post("/api/tasks/ping").header("Origin", "http://localhost:8080")).andExpect(status().isOk());
    }
}
