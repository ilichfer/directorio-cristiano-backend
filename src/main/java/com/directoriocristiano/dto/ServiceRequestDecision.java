package com.directoriocristiano.dto;

/** Cambio de estado de una solicitud. {@code expectedVersion} es la versión que se tenía a la vista (FR-015). */
public record ServiceRequestDecision(Integer expectedVersion, String reason) {}
