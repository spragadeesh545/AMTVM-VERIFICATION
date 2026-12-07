package com.amtvm.evaluation;

/**
 * One labelled document in the evaluation set.
 *
 * @param id       short identifier shown in the results tables
 * @param filename file inside the evaluation dataset directory
 * @param expected ground-truth class
 * @param category plain-language description of the case
 * @param scored   false for behaviour-only cases that are reported but not scored
 * @param note     why the case exists, or why it is not scored
 */
public record EvaluationCase(String id,
                             String filename,
                             Expected expected,
                             String category,
                             boolean scored,
                             String note) {
}
