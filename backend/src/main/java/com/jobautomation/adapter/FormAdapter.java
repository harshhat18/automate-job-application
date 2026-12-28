package com.jobautomation.adapter;

import java.nio.file.Path;
import java.util.List;

import com.jobautomation.dto.FieldAnswer;
import com.jobautomation.dto.Profile;
import com.jobautomation.dto.Question;
import com.jobautomation.dto.SubmitResult;
import com.microsoft.playwright.Page;

/** Knows one job site's application form. */
public interface FormAdapter {

    boolean detects(String url);

    /** Where the form is, given the job's link. */
    default String formUrl(String url) {
        return url;
    }

    List<Question> readQuestions(Page page, Profile profile);

    /** Fills the whole form and returns the ids it could not fill. */
    List<String> fill(Page page, Profile profile, Path resume, List<Question> questions, List<FieldAnswer> answers);

    SubmitResult submit(Page page, boolean hidden);
}
