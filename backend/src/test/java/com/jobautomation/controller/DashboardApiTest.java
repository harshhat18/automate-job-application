package com.jobautomation.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import com.jobautomation.dto.FoundJob;
import com.jobautomation.entity.Job;
import com.jobautomation.repository.CompanyRepository;
import com.jobautomation.repository.JobRepository;
import com.jobautomation.service.SettingsService;
import com.jobautomation.source.impl.BoardSource;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** The actions added for the dashboard. No real job board is called. */
@SpringBootTest(properties = "app.data-dir=target/dashboard-test")
@AutoConfigureMockMvc
class DashboardApiTest {

    @Autowired MockMvc mvc;
    @Autowired JobRepository jobs;
    @Autowired CompanyRepository companies;
    @Autowired SettingsService settings;
    @MockitoBean BoardSource boards;

    private ResultActions send(MockHttpServletRequestBuilder request) throws Exception {
        return mvc.perform(request.header("Host", "localhost:8080"));
    }

    private ResultActions addCompany(String body) throws Exception {
        return send(post("/api/companies").contentType(MediaType.APPLICATION_JSON).content(body));
    }

    @Test
    void aCompanyIsCheckedThenWatchedPausedAndRemoved() throws Exception {
        companies.deleteAll();
        when(boards.fetch(any())).thenReturn(List.of(new FoundJob("Dev", "x", "", "", "", "lever")));

        addCompany("{\"link\":\"https://jobs.lever.co/practice-co/123\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.slug").value("practice-co"))
                .andExpect(jsonPath("$.openJobs").value(1));
        addCompany("{\"ats\":\"lever\",\"slug\":\"practice-co\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("you are already watching this company"));
        addCompany("{\"ats\":\"lever\",\"slug\":\"../x\"}").andExpect(status().isBadRequest());

        Integer id = companies.findAll().get(0).getId();
        send(put("/api/companies/" + id + "/active?value=false")).andExpect(status().isOk());
        send(get("/api/companies")).andExpect(jsonPath("$[0].active").value(false));
        send(delete("/api/companies/" + id)).andExpect(status().isNoContent());
        assertThat(companies.count()).isZero();
    }

    @Test
    void aJobShowsItsDetailsAndOnlyKnownPictures() throws Exception {
        Job job = jobs.save(Job.found(new FoundJob("Java", "Practice Co", "Pune", "https://example.com/d", "Build APIs", "test")));
        send(get("/api/jobs/" + job.getId())).andExpect(jsonPath("$.description").value("Build APIs"));
        send(get("/api/jobs/999999")).andExpect(status().isNotFound());

        Path dir = Files.createDirectories(Path.of("target/dashboard-test/jobs/" + job.getId()));
        Files.writeString(dir.resolve("confirmation.png"), "picture");
        send(get("/api/applications/" + job.getId() + "/screenshots")).andExpect(jsonPath("$[0]").value("confirmation"));
        send(get("/api/applications/" + job.getId() + "/screenshot?name=../secret")).andExpect(status().isNotFound());
    }

    @Test
    void jobsAreFoundByCompanyOrTitle() throws Exception {
        jobs.deleteAll();
        jobs.save(Job.found(new FoundJob("Java developer", "Findme Labs", "Pune", "https://example.com/s1", "", "test")));
        jobs.save(Job.found(new FoundJob("Designer", "Other Co", "Pune", "https://example.com/s2", "", "test")));

        send(get("/api/jobs?q=findme")).andExpect(jsonPath("$.length()").value(1));
        send(get("/api/jobs?q=design&status=FOUND")).andExpect(jsonPath("$[0].company").value("Other Co"));
        send(get("/api/jobs?q=design&status=APPLIED")).andExpect(jsonPath("$.length()").value(0));
        send(get("/api/jobs?q=%25")).andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void aResumePdfBecomesTheMasterResumeAndOtherFilesAreRefused() throws Exception {
        upload("hello".getBytes()).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("this is not a PDF file"));

        upload(pdf("Asha Test, Java developer at a made-up company, builds practice APIs.")).andExpect(status().isOk());
        assertThat(settings.get("resume_master", "")).contains("Java developer");
        assertThat(Path.of("target/dashboard-test/resume/resume.pdf")).exists();
    }

    @Test
    void aBadFieldIsNamed() throws Exception {
        send(put("/api/settings").contentType(MediaType.APPLICATION_JSON).content("""
                {"reviewMode":"review","scoreThreshold":500,"capAts":5,"dryRun":true,"searchQueries":"","sheetId":""}"""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("scoreThreshold must be less than or equal to 100"));
    }

    private ResultActions upload(byte[] bytes) throws Exception {
        return mvc.perform(multipart("/api/resume/pdf").file(new MockMultipartFile("file", "resume.pdf", "application/pdf", bytes))
                .header("Host", "localhost:8080"));
    }

    private static byte[] pdf(String line) throws Exception {
        try (PDDocument document = new PDDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            PDPage page = new PDPage();
            document.addPage(page);
            try (PDPageContentStream text = new PDPageContentStream(document, page)) {
                text.beginText();
                text.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 12);
                text.newLineAtOffset(50, 700);
                text.showText(line);
                text.endText();
            }
            document.save(out);
            return out.toByteArray();
        }
    }
}
