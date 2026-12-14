package com.directoriocristiano.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** "Mis datos": nombre y datos de contacto de la cuenta (specs/003, FR-005). El correo no se edita. */
public record ContactUpdateRequest(
        @NotBlank(message = "Ingresa tu nombre.") @Size(max = 100, message = "El nombre no puede superar los 100 caracteres.")
        String displayName,
        String phone,
        String zone,
        String address
) {}
