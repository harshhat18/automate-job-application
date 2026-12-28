package com.jobautomation.service;

/** Turns LaTeX into a PDF. */
public interface LatexService {

    /**
     * @throws IllegalArgumentException with the LaTeX error when it does not compile
     */
    byte[] pdf(String latex);
}
