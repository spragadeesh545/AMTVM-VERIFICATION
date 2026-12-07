package com.amtvm;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Entry point of the AMTVM backend.
 *
 * <p>AMTVM (Adaptive Multi-Evidence Trust Vector Model) verifies academic certificates
 * by combining several independent evidence sources into an explainable trust score.</p>
 */
@SpringBootApplication
public class AmtvmApplication {

    public static void main(String[] args) {
        SpringApplication.run(AmtvmApplication.class, args);
    }
}
