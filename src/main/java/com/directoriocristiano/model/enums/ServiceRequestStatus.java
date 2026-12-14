package com.directoriocristiano.model.enums;

import com.fasterxml.jackson.annotation.JsonValue;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

import java.util.Arrays;

/**
 * Estado de una solicitud de servicio (specs/003, FR-010). {@code new} es palabra reservada en
 * Java: la constante es {@code new_request}, pero en la base y en el JSON vale {@code "new"}.
 */
public enum ServiceRequestStatus {
    new_request("new"),
    accepted("accepted"),
    rejected("rejected"),
    completed("completed"),
    cancelled("cancelled");

    private final String value;

    ServiceRequestStatus(String value) {
        this.value = value;
    }

    @JsonValue
    public String value() {
        return value;
    }

    public static ServiceRequestStatus fromValue(String value) {
        return Arrays.stream(values())
                .filter(s -> s.value.equals(value))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Estado de solicitud desconocido: " + value));
    }

    @Converter(autoApply = true)
    public static class DbConverter implements AttributeConverter<ServiceRequestStatus, String> {
        @Override
        public String convertToDatabaseColumn(ServiceRequestStatus status) {
            return status == null ? null : status.value;
        }

        @Override
        public ServiceRequestStatus convertToEntityAttribute(String value) {
            return value == null ? null : fromValue(value);
        }
    }
}
