package com.directoriocristiano.service;

import com.directoriocristiano.repository.ZoneRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.lenient;

/** Reglas de teléfono, zona y dirección del registro y "Mis datos" (specs/003, FR-002, FR-003). */
@ExtendWith(MockitoExtension.class)
class ContactDataValidatorTest {

    @Mock
    private ZoneRepository zoneRepository;

    private ContactDataValidator validator;

    @BeforeEach
    void setUp() {
        validator = new ContactDataValidator(zoneRepository);
        lenient().when(zoneRepository.existsByName("Zona Norte")).thenReturn(true);
    }

    @Test
    void aceptaTelefonosChilenosEInternacionales() {
        assertThat(validator.phone(" +56 9 1234 5678 ")).isEqualTo("+56 9 1234 5678");
        assertThat(validator.phone("(2) 2345-6789")).isEqualTo("(2) 2345-6789");
    }

    @Test
    void rechazaTelefonosInvalidos() {
        for (String bad : new String[]{null, "", "123", "abc12345678", "+56 9 1234 5678 99999", "56+912345678"}) {
            assertThatThrownBy(() -> validator.phone(bad)).isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Test
    void laZonaDebeExistir() {
        assertThat(validator.zone("Zona Norte")).isEqualTo("Zona Norte");
        assertThatThrownBy(() -> validator.zone("Marte")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> validator.zone(" ")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void direccionVaciaEsNulaYLargaSeRechaza() {
        assertThat(validator.address("  ")).isNull();
        assertThat(validator.address(" Pasaje 1 ")).isEqualTo("Pasaje 1");
        assertThatThrownBy(() -> validator.address("x".repeat(301))).isInstanceOf(IllegalArgumentException.class);
    }
}
