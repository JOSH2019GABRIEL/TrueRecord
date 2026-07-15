package com.recordiq.controller;

import com.recordiq.dto.MatchingJobResponse;
import com.recordiq.security.UserPrincipal;
import com.recordiq.service.MatchingService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/matching-jobs")
public class MatchingJobController {

    private final MatchingService matchingService;

    public MatchingJobController(MatchingService matchingService) {
        this.matchingService = matchingService;
    }

    @GetMapping("/{jobId}")
    public MatchingJobResponse getStatus(@AuthenticationPrincipal UserPrincipal principal, @PathVariable UUID jobId) {
        return matchingService.getJobStatus(principal.getOrganizationId(), jobId);
    }
}