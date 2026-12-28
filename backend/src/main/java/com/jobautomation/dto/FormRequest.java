package com.jobautomation.dto;

import java.nio.file.Path;
import java.util.List;
import java.util.function.Function;

/** What is needed to fill a company form. The answerer is asked only about real questions. */
public record FormRequest(Profile profile, Path resume, Path shotDir, Function<List<Question>, List<FieldAnswer>> answerer) {
}
