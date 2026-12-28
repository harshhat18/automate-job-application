package com.jobautomation.browser;

import java.util.ArrayList;
import java.util.List;

import com.jobautomation.dto.FieldAnswer;
import com.jobautomation.dto.Question;

/** What has been asked and filled so far, across the pages of one form. */
public class FormState {

    public final List<Question> questions = new ArrayList<>();
    public final List<FieldAnswer> filled = new ArrayList<>();
    public boolean uploaded;
}
