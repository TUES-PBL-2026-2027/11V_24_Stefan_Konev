package com.sharelab.presentation.controller;

import com.sharelab.application.EquipmentService;
import com.sharelab.config.AuthenticatedUser;
import com.sharelab.domain.model.EquipmentSearchCriteria;
import com.sharelab.presentation.dto.request.CreateEquipmentRequest;
import com.sharelab.presentation.dto.request.UpdateEquipmentRequest;
import com.sharelab.presentation.dto.response.EquipmentResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/equipment")
public class EquipmentController {

    private final EquipmentService equipmentService;

    public EquipmentController(EquipmentService equipmentService) {
        this.equipmentService = equipmentService;
    }

    @GetMapping
    public ResponseEntity<List<EquipmentResponse>> searchActive(
            @RequestParam(required = false) String name,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) Long organizationId
    ) {
        EquipmentSearchCriteria criteria = new EquipmentSearchCriteria(name, categoryId, organizationId);
        return ResponseEntity.ok(equipmentService.searchActiveEquipment(criteria));
    }

    @GetMapping("/mine")
    @PreAuthorize("hasRole('ORG_ADMIN')")
    public ResponseEntity<List<EquipmentResponse>> listOwnOrganization(
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.ok(equipmentService.listOwnOrganizationEquipment(currentUser.getUserId()));
    }

    @GetMapping("/{id}")
    public ResponseEntity<EquipmentResponse> getById(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @PathVariable Long id
    ) {
        return ResponseEntity.ok(equipmentService.getEquipmentById(currentUser.getUserId(), id));
    }

    @PostMapping
    public ResponseEntity<EquipmentResponse> create(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @Valid @RequestBody CreateEquipmentRequest request
    ) {
        EquipmentResponse created = equipmentService.createEquipment(currentUser.getUserId(), request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ORG_ADMIN')")
    public ResponseEntity<EquipmentResponse> update(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @PathVariable Long id,
            @Valid @RequestBody UpdateEquipmentRequest request
    ) {
        return ResponseEntity.ok(equipmentService.updateEquipment(currentUser.getUserId(), id, request));
    }

    @PatchMapping("/{id}/deactivate")
    @PreAuthorize("hasRole('ORG_ADMIN')")
    public ResponseEntity<EquipmentResponse> deactivate(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @PathVariable Long id
    ) {
        return ResponseEntity.ok(equipmentService.deactivateEquipment(currentUser.getUserId(), id));
    }

    @PatchMapping("/{id}/reactivate")
    @PreAuthorize("hasRole('ORG_ADMIN')")
    public ResponseEntity<EquipmentResponse> reactivate(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @PathVariable Long id
    ) {
        return ResponseEntity.ok(equipmentService.reactivateEquipment(currentUser.getUserId(), id));
    }
}
