package com.recordiq.controller;

import com.recordiq.domain.entity.Project;
import com.recordiq.repository.ProjectRepository;
import com.recordiq.security.UserPrincipal;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/**
 * Minimal project CRUD so Phase 1 imports have somewhere to attach. Full
 * project configuration (connectors, field mapping, matching rules) is
 * Phase 2/3 - this intentionally stays thin.
 */
@RestController
@RequestMapping("/api/v1/projects")
public class ProjectController {

    private final ProjectRepository projectRepository;

    public ProjectController(ProjectRepository projectRepository) {
        this.projectRepository = projectRepository;
    }

    public record CreateProjectRequest(@NotBlank String name, String description) {}
    public record ProjectResponse(UUID id, String name, String description, boolean active) {}

    @GetMapping
    public List<ProjectResponse> list(@AuthenticationPrincipal UserPrincipal principal) {
        return projectRepository.findAllByOrganizationId(principal.getOrganizationId()).stream()
                .map(p -> new ProjectResponse(p.getId(), p.getName(), p.getDescription(), p.isActive()))
                .toList();
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN','DATA_MANAGER')")
    public ResponseEntity<ProjectResponse> create(@AuthenticationPrincipal UserPrincipal principal,
                                                   @org.springframework.web.bind.annotation.RequestBody CreateProjectRequest request) {
        Project project = new Project();
        project.setOrganizationId(principal.getOrganizationId());
        project.setName(request.name());
        project.setDescription(request.description());
        project.setActive(true);
        project = projectRepository.save(project);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(new ProjectResponse(project.getId(), project.getName(), project.getDescription(), project.isActive()));
    }
}
