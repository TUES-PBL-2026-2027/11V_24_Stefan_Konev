package com.sharelab.presentation.controller;

import com.sharelab.application.OrganizationService;
import com.sharelab.config.AuthenticatedUser;
import com.sharelab.presentation.dto.request.UpdateOrganizationRequest;
import com.sharelab.presentation.dto.response.OrganizationResponse;
import com.sharelab.presentation.dto.response.OrganizationSummaryResponse;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/organizations")
public class OrganizationController {

    private final OrganizationService organizationService;

    public OrganizationController(OrganizationService organizationService) {
        this.organizationService = organizationService;
    }

    @GetMapping
    public ResponseEntity<List<OrganizationSummaryResponse>> listActive() {
        return ResponseEntity.ok(organizationService.listActiveOrganizations());
    }

    @GetMapping("/me")
    @PreAuthorize("hasRole('ORG_ADMIN')")
    public ResponseEntity<OrganizationResponse> getOwnOrganization(
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.ok(organizationService.getOwnOrganization(currentUser.getUserId()));
    }

    @PutMapping("/me")
    @PreAuthorize("hasRole('ORG_ADMIN')")
    public ResponseEntity<OrganizationResponse> updateOwnOrganization(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @Valid @RequestBody UpdateOrganizationRequest request
    ) {
        return ResponseEntity.ok(organizationService.updateOwnOrganization(currentUser.getUserId(), request));
    }
}
