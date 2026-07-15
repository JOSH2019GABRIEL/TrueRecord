package com.recordiq.dto;

import com.recordiq.service.matching.FieldMatchRule;

import java.util.List;

public record CreateMatchingRuleRequest(String name, List<FieldMatchRule> fieldRules, Double confidenceThreshold) {
}