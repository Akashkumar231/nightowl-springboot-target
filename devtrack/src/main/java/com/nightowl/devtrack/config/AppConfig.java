package com.nightowl.devtrack.config;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class AppConfig {

    /**
     * Injectable clock so time-dependent rules can be tested deterministically.
     */
    @Bean
    public Clock clock() {
        return Clock.systemDefaultZone();
    }
}
