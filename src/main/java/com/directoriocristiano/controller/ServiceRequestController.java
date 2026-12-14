package com.directoriocristiano.controller;

import com.directoriocristiano.dto.ServiceRequestCreateRequest;
import com.directoriocristiano.dto.ServiceRequestDecision;
import com.directoriocristiano.dto.ServiceRequestResponse;
import com.directoriocristiano.model.entity.User;
import com.directoriocristiano.model.enums.ServiceRequestStatus;
import com.directoriocristiano.service.IServiceRequestService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/** Solicitudes de servicio (specs/003, contracts/api.md). Todas las rutas requieren sesión. */
@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class ServiceRequestController {

    private final IServiceRequestService serviceRequestService;

    @PostMapping("/businesses/{businessId}/service-requests")
    public ResponseEntity<ServiceRequestResponse> create(
            @PathVariable UUID businessId,
            @RequestBody ServiceRequestCreateRequest request,
            @AuthenticationPrincipal User user) {
        return ResponseEntity.status(HttpStatus.CREATED).body(serviceRequestService.create(businessId, request, user));
    }

    @GetMapping("/businesses/{businessId}/service-requests")
    public ResponseEntity<List<ServiceRequestResponse>> listForBusiness(
            @PathVariable UUID businessId,
            @RequestParam(required = false) String status,
            @AuthenticationPrincipal User user) {
        ServiceRequestStatus filter = status == null || status.isBlank() ? null : ServiceRequestStatus.fromValue(status);
        return ResponseEntity.ok(serviceRequestService.listForBusiness(businessId, filter, user));
    }

    @GetMapping("/service-requests/mine")
    public ResponseEntity<List<ServiceRequestResponse>> mine(@AuthenticationPrincipal User user) {
        return ResponseEntity.ok(serviceRequestService.listMine(user));
    }

    @PostMapping("/service-requests/{id}/cancel")
    public ResponseEntity<ServiceRequestResponse> cancel(
            @PathVariable UUID id, @RequestBody(required = false) ServiceRequestDecision decision,
            @AuthenticationPrincipal User user) {
        return ResponseEntity.ok(serviceRequestService.cancel(id, decision, user));
    }

    @PostMapping("/service-requests/{id}/accept")
    public ResponseEntity<ServiceRequestResponse> accept(
            @PathVariable UUID id, @RequestBody(required = false) ServiceRequestDecision decision,
            @AuthenticationPrincipal User user) {
        return ResponseEntity.ok(serviceRequestService.accept(id, decision, user));
    }

    @PostMapping("/service-requests/{id}/reject")
    public ResponseEntity<ServiceRequestResponse> reject(
            @PathVariable UUID id, @RequestBody(required = false) ServiceRequestDecision decision,
            @AuthenticationPrincipal User user) {
        return ResponseEntity.ok(serviceRequestService.reject(id, decision, user));
    }

    @PostMapping("/service-requests/{id}/complete")
    public ResponseEntity<ServiceRequestResponse> complete(
            @PathVariable UUID id, @RequestBody(required = false) ServiceRequestDecision decision,
            @AuthenticationPrincipal User user) {
        return ResponseEntity.ok(serviceRequestService.complete(id, decision, user));
    }
}
