package com.directoriocristiano.dto;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Solicitud enviada desde la ficha de una tienda (contracts/api.md). Se valida en el servicio. */
public record ServiceRequestCreateRequest(
        List<UUID> serviceIds,
        String message,
        LocalDate preferredDate
) {}
