package com.recordiq.controller;

import com.recordiq.dto.DuplicateCandidateResponse;
import com.recordiq.dto.LinkRecordsRequest;
import com.recordiq.dto.MergeCandidateRequest;
import com.recordiq.security.UserPrincipal;
import com.recordiq.service.ReviewQueueService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
public class ReviewQueueController {

    private final ReviewQueueService reviewQueueService;

    public ReviewQueueController(ReviewQueueService reviewQueueService) {
        this.reviewQueueService = reviewQueueService;
    }

    @GetMapping("/api/v1/matching-jobs/{jobId}/candidates")
    public List<DuplicateCandidateResponse> listCandidates(@AuthenticationPrincipal UserPrincipal principal,
                                                           @PathVariable UUID jobId) {
        return reviewQueueService.listCandidates(principal.getOrganizationId(), jobId);
    }

    @PostMapping("/api/v1/duplicate-candidates/{candidateId}/merge")
    @PreAuthorize("hasAnyRole('ADMIN','DATA_MANAGER','REVIEWER')")
    public DuplicateCandidateResponse merge(@AuthenticationPrincipal UserPrincipal principal,
                                            @PathVariable UUID candidateId,
                                            @RequestBody MergeCandidateRequest request) {
        return reviewQueueService.merge(principal.getOrganizationId(), candidateId, request.survivingRecordId(), principal);
    }

    @PostMapping("/api/v1/duplicate-candidates/{candidateId}/archive")
    @PreAuthorize("hasAnyRole('ADMIN','DATA_MANAGER','REVIEWER')")
    public DuplicateCandidateResponse archive(@AuthenticationPrincipal UserPrincipal principal,
                                              @PathVariable UUID candidateId,
                                              @RequestParam UUID recordId) {
        return reviewQueueService.archive(principal.getOrganizationId(), candidateId, recordId, principal);
    }

    @DeleteMapping("/api/v1/duplicate-candidates/{candidateId}")
    @PreAuthorize("hasAnyRole('ADMIN','DATA_MANAGER','REVIEWER')")
    public void delete(@AuthenticationPrincipal UserPrincipal principal,
                       @PathVariable UUID candidateId,
                       @RequestParam UUID recordId) {
        reviewQueueService.delete(principal.getOrganizationId(), candidateId, recordId, principal);
    }

    @PostMapping("/api/v1/duplicate-candidates/{candidateId}/keep-separate")
    @PreAuthorize("hasAnyRole('ADMIN','DATA_MANAGER','REVIEWER')")
    public DuplicateCandidateResponse keepSeparate(@AuthenticationPrincipal UserPrincipal principal,
                                                   @PathVariable UUID candidateId) {
        return reviewQueueService.keepSeparate(principal.getOrganizationId(), candidateId, principal);
    }

    @PostMapping("/api/v1/duplicate-candidates/{candidateId}/link")
    @PreAuthorize("hasAnyRole('ADMIN','DATA_MANAGER','REVIEWER')")
    public DuplicateCandidateResponse link(@AuthenticationPrincipal UserPrincipal p, @PathVariable UUID candidateId,
                                           @RequestBody LinkRecordsRequest request) {
        return reviewQueueService.link(p.getOrganizationId(), candidateId, request.note(), p);
    }

    @PostMapping("/api/v1/duplicate-candidates/{candidateId}/save-for-later")
    @PreAuthorize("hasAnyRole('ADMIN','DATA_MANAGER','REVIEWER')")
    public DuplicateCandidateResponse saveForLater(@AuthenticationPrincipal UserPrincipal p, @PathVariable UUID candidateId) {
        return reviewQueueService.saveForLater(p.getOrganizationId(), candidateId, p);
    }

    @PostMapping("/api/v1/duplicate-candidates/{candidateId}/reopen")
    @PreAuthorize("hasAnyRole('ADMIN','DATA_MANAGER','REVIEWER')")
    public DuplicateCandidateResponse reopen(@AuthenticationPrincipal UserPrincipal p, @PathVariable UUID candidateId) {
        return reviewQueueService.reopen(p.getOrganizationId(), candidateId, p);
    }
}