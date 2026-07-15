package com.recordiq.controller;

import com.recordiq.dto.CreateMatchingRuleRequest;
import com.recordiq.dto.MatchingJobResponse;
import com.recordiq.dto.MatchingRuleResponse;
import com.recordiq.security.UserPrincipal;
import com.recordiq.service.MatchingService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/datasets/{datasetId}/matching-rules")
public class MatchingController {

    private final MatchingService matchingService;

    public MatchingController(MatchingService matchingService) {
        this.matchingService = matchingService;
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN','DATA_MANAGER')")
    public ResponseEntity<MatchingRuleResponse> createRule(@AuthenticationPrincipal UserPrincipal principal,
                                                           @PathVariable UUID datasetId,
                                                           @RequestBody CreateMatchingRuleRequest request) {
        var response = matchingService.createRule(principal.getOrganizationId(), datasetId, request, principal);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping
    public List<MatchingRuleResponse> listRules(@AuthenticationPrincipal UserPrincipal principal,
                                                @PathVariable UUID datasetId) {
        return matchingService.listRules(principal.getOrganizationId(), datasetId);
    }

    @PostMapping("/{ruleId}/run")
    @PreAuthorize("hasAnyRole('ADMIN','DATA_MANAGER')")
    public ResponseEntity<MatchingJobResponse> runMatching(@AuthenticationPrincipal UserPrincipal principal,
                                                           @PathVariable UUID datasetId,
                                                           @PathVariable UUID ruleId) {
        var response = matchingService.startMatchingJob(principal.getOrganizationId(), ruleId, principal);
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(response);
    }
}