package com.amtvm.evaluation;

import java.nio.file.Paths;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * Entry point for the offline evaluation.
 *
 * <p>Enabled only with {@code --app.evaluation.enabled=true}. It runs after the data
 * seeder, writes the results document, and exits the JVM. The normal web application
 * never creates this bean.</p>
 */
@Component
@Order(100)
@ConditionalOnProperty(name = "app.evaluation.enabled", havingValue = "true")
public class EvaluationRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(EvaluationRunner.class);

    private final EvaluationService evaluationService;
    private final ConfigurableApplicationContext context;
    private final String singleFile;

    public EvaluationRunner(EvaluationService evaluationService,
                            ConfigurableApplicationContext context,
                            @Value("${app.evaluation.file:}") String singleFile) {
        this.evaluationService = evaluationService;
        this.context = context;
        this.singleFile = singleFile;
    }

    @Override
    public void run(ApplicationArguments args) throws Exception {
        if (singleFile != null && !singleFile.isBlank()) {
            log.warn("Single-file check mode: verification history will be reset.");
            evaluationService.runSingleFile(Paths.get(singleFile));
            System.exit(SpringApplication.exit(context, () -> 0));
            return;
        }

        log.warn("Evaluation mode is on: verification history will be reset.");
        EvaluationReport report = evaluationService.run();

        Metrics metrics = report.amtvm();
        log.info("AMTVM binary metrics: TP={} FP={} TN={} FN={} accuracy={}",
                metrics.truePositive(), metrics.falsePositive(),
                metrics.trueNegative(), metrics.falseNegative(),
                String.format("%.2f", metrics.accuracy()));
        log.info("Three-class accuracy: {}/{}", report.threeClassCorrect(), report.threeClassTotal());
        log.info("Wrote docs/evaluation-results.md and docs/evaluation-cases.csv");

        System.exit(SpringApplication.exit(context, () -> 0));
    }
}
