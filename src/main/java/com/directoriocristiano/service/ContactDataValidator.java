package com.directoriocristiano.service;

import com.directoriocristiano.repository.ZoneRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.regex.Pattern;

/**
 * Valida y normaliza los datos de contacto de una cuenta (specs/003, R2). Lo usan el registro,
 * "Mis datos" y el envío de solicitudes, para que las tres vías apliquen las mismas reglas.
 */
@Component
@RequiredArgsConstructor
public class ContactDataValidator {

    static final String INVALID_PHONE = "Ingresa un teléfono válido (8 a 15 dígitos).";
    static final String INVALID_ZONE = "Elige una zona de la lista.";
    static final String ADDRESS_TOO_LONG = "La dirección no puede superar los 300 caracteres.";
    static final int MAX_ADDRESS = 300;

    private static final Pattern PHONE_CHARS = Pattern.compile("^\\+?[0-9 ()-]+$");

    private final ZoneRepository zoneRepository;

    /** Teléfono recortado; lanza {@link IllegalArgumentException} si no es plausible. */
    public String phone(String raw) {
        String phone = trimToNull(raw);
        if (phone == null || !PHONE_CHARS.matcher(phone).matches()) {
            throw new IllegalArgumentException(INVALID_PHONE);
        }
        long digits = phone.chars().filter(Character::isDigit).count();
        if (digits < 8 || digits > 15 || phone.length() > 30) {
            throw new IllegalArgumentException(INVALID_PHONE);
        }
        return phone;
    }

    /** Zona existente en el catálogo del directorio. */
    public String zone(String raw) {
        String zone = trimToNull(raw);
        if (zone == null || !zoneRepository.existsByName(zone)) {
            throw new IllegalArgumentException(INVALID_ZONE);
        }
        return zone;
    }

    /** Dirección opcional: vacía se guarda como null. */
    public String address(String raw) {
        String address = trimToNull(raw);
        if (address != null && address.length() > MAX_ADDRESS) {
            throw new IllegalArgumentException(ADDRESS_TOO_LONG);
        }
        return address;
    }

    static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
