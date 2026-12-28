package com.jobautomation.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.nio.file.Files;
import java.nio.file.Path;

import com.jobautomation.service.impl.LatexServiceImpl;

import org.junit.jupiter.api.Test;

/** Uses the real compiler, and is skipped on a computer that does not have it. */
class LatexServiceTest {

    static final Path TECTONIC = Path.of("../data/tools/tectonic/tectonic.exe");

    @Test
    void compilesAndReportsMistakes() {
        assumeTrue(Files.isRegularFile(TECTONIC));
        LatexService latex = new LatexServiceImpl(TECTONIC.toString(), "target/no-assets");
        assertThat(latex.pdf("\\documentclass{article}\\begin{document}Hello\\end{document}")).startsWith("%PDF".getBytes());
        assertThat(latex.pdf("\\documentclass{article}\\pdfgentounicode=1\\pdfglyphtounicode{A}{0041}\\begin{document}Hi\\end{document}")).isNotEmpty();
        assertThatThrownBy(() -> latex.pdf("\\documentclass{article}\\begin{document}\\nope\\end{document}"))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("Undefined control sequence");
    }
}
