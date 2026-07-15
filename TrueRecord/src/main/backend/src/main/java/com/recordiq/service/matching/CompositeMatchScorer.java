package com.recordiq.service.matching;

import com.recordiq.service.matching.matcher.FieldMatcherRegistry;

import java.util.List;
import java.util.Map;

/**
 * Combines per-field matcher scores into a single composite confidence score,
 * weighted-average style (Spec 7.1 "AI-assisted matching... blends the above
 * signals into a single confidence score"). A field contributes 0 to the
 * numerator when either side is missing that value, but the weight still counts
 * toward the denominator - a pair with lots of missing data naturally scores
 * lower rather than being excluded from comparison.
 */
public class CompositeMatchScorer {

    private final FieldMatcherRegistry matcherRegistry;

    public CompositeMatchScorer(FieldMatcherRegistry matcherRegistry) {
        this.matcherRegistry = matcherRegistry;
    }

    public record FieldScoreDetail(String field, com.recordiq.domain.enums.MatchAlgorithm algorithm,
                                   double weight, double score) {
    }

    public record CompositeScoreResult(double compositeScore, List<FieldScoreDetail> fieldDetails) {
    }

    public CompositeScoreResult score(List<FieldMatchRule> rules, Map<String, String> recordA, Map<String, String> recordB) {
        double weightedSum = 0.0;
        double totalWeight = 0.0;
        java.util.List<FieldScoreDetail> details = new java.util.ArrayList<>();

        for (FieldMatchRule rule : rules) {
            if (rule.weight() <= 0) continue;

            String valueA = recordA.get(rule.sourceField());
            String valueB = recordB.get(rule.sourceField());
            double fieldScore = matcherRegistry.get(rule.algorithm()).score(valueA, valueB, rule.params());

            weightedSum += fieldScore * rule.weight();
            totalWeight += rule.weight();
            details.add(new FieldScoreDetail(rule.sourceField(), rule.algorithm(), rule.weight(), fieldScore));
        }

        double composite = totalWeight > 0 ? weightedSum / totalWeight : 0.0;
        return new CompositeScoreResult(composite, details);
    }
}