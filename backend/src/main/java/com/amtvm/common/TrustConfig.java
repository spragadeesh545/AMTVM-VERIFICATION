package com.amtvm.common;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.amtvm.trust.TrustEngine;

/**
 * Wires the framework-free trust engine into the application.
 *
 * <p>The engine itself carries no Spring annotations; this is the only place that
 * connects it, which keeps {@code com.amtvm.trust} pure and independently testable.</p>
 */
@Configuration
public class TrustConfig {

    @Bean
    public TrustEngine trustEngine() {
        return new TrustEngine();
    }
}
