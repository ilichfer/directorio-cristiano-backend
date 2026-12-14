package com.directoriocristiano.dto;

import com.directoriocristiano.model.entity.ServiceRequest;
import com.directoriocristiano.model.enums.ServiceRequestStatus;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Solicitud vista por el cliente que la envió o por el dueño de la tienda: los únicos que pueden
 * leerla, por eso incluye los datos de contacto copiados (FR-013).
 */
public record ServiceRequestResponse(
        UUID id,
        int version,
        ServiceRequestStatus status,
        UUID businessId,
        String businessName,
        List<String> services,
        String message,
        LocalDate preferredDate,
        Instant createdAt,
        Instant respondedAt,
        Instant completedAt,
        String rejectionReason,
        Requester requester
) {
    public static ServiceRequestResponse from(ServiceRequest r) {
        return new ServiceRequestResponse(
                r.getId(),
                r.getVersion(),
                r.getStatus(),
                r.getBusiness().getId(),
                r.getBusiness().getName(),
                List.copyOf(r.getServices()),
                r.getMessage(),
                r.getPreferredDate(),
                r.getCreatedAt(),
                r.getRespondedAt(),
                r.getCompletedAt(),
                r.getRejectionReason(),
                new Requester(r.getRequesterName(), r.getRequesterPhone(), r.getRequesterZone(), r.getRequesterAddress())
        );
    }

    public record Requester(String name, String phone, String zone, String address) {}
}
