package com.recordiq.config;

import com.recordiq.service.matching.CompositeMatchScorer;
import com.recordiq.service.matching.matcher.FieldMatcherRegistry;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class MatchingConfig {
    @Bean
    public CompositeMatchScorer compositeMatchScorer(FieldMatcherRegistry registry) {
        return new CompositeMatchScorer(registry);
    }
}