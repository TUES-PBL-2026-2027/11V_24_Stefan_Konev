package com.sharelab.presentation.controller;

import com.sharelab.application.ReservationService;
import com.sharelab.config.AuthenticatedUser;
import com.sharelab.presentation.dto.request.CreateReservationRequest;
import com.sharelab.presentation.dto.response.ReservationResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/reservations")
public class ReservationController {

    private final ReservationService reservationService;

    public ReservationController(ReservationService reservationService) {
        this.reservationService = reservationService;
    }

    @PostMapping
    public ResponseEntity<ReservationResponse> create(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @Valid @RequestBody CreateReservationRequest request
    ) {
        ReservationResponse created = reservationService.createReservation(currentUser.getUserId(), request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping("/my")
    public ResponseEntity<List<ReservationResponse>> listMy(
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.ok(reservationService.listMyReservations(currentUser.getUserId()));
    }

    @GetMapping("/incoming")
    @PreAuthorize("hasRole('ORG_ADMIN')")
    public ResponseEntity<List<ReservationResponse>> listIncoming(
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.ok(reservationService.listIncomingReservations(currentUser.getUserId()));
    }

    @PostMapping("/{id}/approve")
    @PreAuthorize("hasRole('ORG_ADMIN')")
    public ResponseEntity<ReservationResponse> approve(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @PathVariable Long id
    ) {
        return ResponseEntity.ok(reservationService.approveReservation(currentUser.getUserId(), id));
    }

    @PostMapping("/{id}/reject")
    @PreAuthorize("hasRole('ORG_ADMIN')")
    public ResponseEntity<ReservationResponse> reject(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @PathVariable Long id
    ) {
        return ResponseEntity.ok(reservationService.rejectReservation(currentUser.getUserId(), id));
    }
}
