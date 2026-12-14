package com.directoriocristiano.service;

import com.directoriocristiano.dto.ServiceRequestCreateRequest;
import com.directoriocristiano.dto.ServiceRequestDecision;
import com.directoriocristiano.dto.ServiceRequestResponse;
import com.directoriocristiano.exception.ConflictException;
import com.directoriocristiano.exception.ForbiddenException;
import com.directoriocristiano.exception.ResourceNotFoundException;
import com.directoriocristiano.model.entity.Business;
import com.directoriocristiano.model.entity.ServiceItem;
import com.directoriocristiano.model.entity.ServiceRequest;
import com.directoriocristiano.model.entity.User;
import com.directoriocristiano.model.enums.BusinessStatus;
import com.directoriocristiano.model.enums.ServiceRequestStatus;
import com.directoriocristiano.model.enums.UserType;
import com.directoriocristiano.repository.BusinessRepository;
import com.directoriocristiano.repository.ServiceRequestRepository;
import com.directoriocristiano.repository.UserRepository;
import com.directoriocristiano.repository.ZoneRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Reglas de envío y transiciones de las solicitudes de servicio (specs/003, FR-007 a FR-015). */
@ExtendWith(MockitoExtension.class)
class ServiceRequestServiceTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 14);

    @Mock
    private ServiceRequestRepository requestRepository;
    @Mock
    private BusinessRepository businessRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private ZoneRepository zoneRepository;

    private ServiceRequestServiceImpl service;

    private User owner;
    private User client;
    private Business shop;
    private ServiceItem bread;
    private ServiceItem cake;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(TODAY.atStartOfDay().toInstant(ZoneOffset.UTC), ZoneOffset.UTC);
        service = new ServiceRequestServiceImpl(requestRepository, businessRepository, userRepository,
                new ContactDataValidator(zoneRepository), clock);

        owner = user("duena@correo.cl");
        client = user("cliente@correo.cl");
        client.setPhone("+56 9 1234 5678");
        client.setZone("Zona Centro");
        client.setAddress("Pasaje Los Aromos 214");

        shop = Business.builder().id(UUID.randomUUID()).owner(owner).name("Pan y Sazón")
                .status(BusinessStatus.published).services(new ArrayList<>()).build();
        bread = ServiceItem.builder().id(UUID.randomUUID()).business(shop).name("Pan amasado").sortOrder(1).build();
        cake = ServiceItem.builder().id(UUID.randomUUID()).business(shop).name("Torta").sortOrder(2).build();
        shop.getServices().addAll(List.of(bread, cake));

        lenient().when(businessRepository.findById(shop.getId())).thenReturn(Optional.of(shop));
        lenient().when(userRepository.findById(client.getId())).thenReturn(Optional.of(client));
        lenient().when(userRepository.findById(owner.getId())).thenReturn(Optional.of(owner));
        lenient().when(zoneRepository.existsByName(anyString())).thenAnswer(inv -> "Zona Centro".equals(inv.getArgument(0)));
        lenient().when(requestRepository.saveAndFlush(any(ServiceRequest.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    // ---------------------------------------------------------------- Envío (US2)

    @Test
    void enviarGuardaCopiaDeDatosYServiciosEnOrdenDelCatalogo() {
        ServiceRequestResponse response = service.create(shop.getId(),
                new ServiceRequestCreateRequest(List.of(cake.getId(), bread.getId()), "Necesito para el sábado", TODAY), client);

        assertThat(response.status()).isEqualTo(ServiceRequestStatus.new_request);
        assertThat(response.services()).containsExactly("Pan amasado", "Torta");
        assertThat(response.requester().phone()).isEqualTo("+56 9 1234 5678");
        assertThat(response.requester().zone()).isEqualTo("Zona Centro");
        assertThat(response.requester().address()).isEqualTo("Pasaje Los Aromos 214");
    }

    @Test
    void tiendaSinCatalogoSeEnviaComoConsultaGeneral() {
        shop.getServices().clear();

        ServiceRequestResponse response = service.create(shop.getId(),
                new ServiceRequestCreateRequest(List.of(), "¿Hacen despacho a domicilio?", null), client);

        assertThat(response.services()).containsExactly("Consulta general");
    }

    @Test
    void conCatalogoHayQueElegirAlMenosUnServicio() {
        assertThatThrownBy(() -> service.create(shop.getId(),
                new ServiceRequestCreateRequest(List.of(), "Necesito para el sábado", null), client))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("al menos un servicio");
    }

    @Test
    void noSePuedeElegirUnServicioDeOtraTienda() {
        assertThatThrownBy(() -> service.create(shop.getId(),
                new ServiceRequestCreateRequest(List.of(UUID.randomUUID()), "Necesito para el sábado", null), client))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("solo servicios de esta tienda");
    }

    @Test
    void tiendaNoPublicadaNoRecibeSolicitudes() {
        shop.setStatus(BusinessStatus.paused);

        assertThatThrownBy(() -> service.create(shop.getId(),
                new ServiceRequestCreateRequest(List.of(bread.getId()), "Necesito para el sábado", null), client))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void nadieSolicitaASuPropiaTienda() {
        owner.setPhone("+56 9 8765 4321");
        owner.setZone("Zona Centro");

        assertThatThrownBy(() -> service.create(shop.getId(),
                new ServiceRequestCreateRequest(List.of(bread.getId()), "Necesito para el sábado", null), owner))
                .isInstanceOf(ForbiddenException.class);
    }

    @Test
    void sinTelefonoNiZonaSePidenLosDatos() {
        client.setPhone(null);

        assertThatThrownBy(() -> service.create(shop.getId(),
                new ServiceRequestCreateRequest(List.of(bread.getId()), "Necesito para el sábado", null), client))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("Mis datos");
        verify(requestRepository, never()).saveAndFlush(any());
    }

    @Test
    void mensajeCortoYFechaPasadaSeRechazan() {
        assertThatThrownBy(() -> service.create(shop.getId(),
                new ServiceRequestCreateRequest(List.of(bread.getId()), "Hola", null), client))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("10 y 1000");
        assertThatThrownBy(() -> service.create(shop.getId(),
                new ServiceRequestCreateRequest(List.of(bread.getId()), "Necesito para el sábado", TODAY.minusDays(1)), client))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("anterior a hoy");
    }

    @Test
    void unaSolaSolicitudNuevaPorTienda() {
        ServiceRequest existing = request(ServiceRequestStatus.new_request);
        when(requestRepository.findFirstByBusinessIdAndRequesterIdAndStatus(
                shop.getId(), client.getId(), ServiceRequestStatus.new_request)).thenReturn(Optional.of(existing));

        assertThatThrownBy(() -> service.create(shop.getId(),
                new ServiceRequestCreateRequest(List.of(bread.getId()), "Necesito para el sábado", null), client))
                .isInstanceOf(ConflictException.class)
                .satisfies(e -> assertThat(((ServiceRequestResponse) ((ConflictException) e).getCurrent()).id())
                        .isEqualTo(existing.getId()));
    }

    // ---------------------------------------------------------------- Cancelar (US2)

    @Test
    void elClientePuedeCancelarUnaNueva() {
        ServiceRequest r = request(ServiceRequestStatus.new_request);

        ServiceRequestResponse response = service.cancel(r.getId(), new ServiceRequestDecision(0, null), client);

        assertThat(response.status()).isEqualTo(ServiceRequestStatus.cancelled);
    }

    @Test
    void noSeCancelaUnaYaAceptada() {
        ServiceRequest r = request(ServiceRequestStatus.accepted);

        assertThatThrownBy(() -> service.cancel(r.getId(), new ServiceRequestDecision(0, null), client))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    void otroUsuarioNoCancela() {
        ServiceRequest r = request(ServiceRequestStatus.new_request);

        assertThatThrownBy(() -> service.cancel(r.getId(), new ServiceRequestDecision(0, null), owner))
                .isInstanceOf(ForbiddenException.class);
    }

    // ---------------------------------------------------------------- Dueño (US3)

    @Test
    void elDuenoAceptaYDespuesCompleta() {
        ServiceRequest r = request(ServiceRequestStatus.new_request);

        assertThat(service.accept(r.getId(), new ServiceRequestDecision(0, null), owner).status())
                .isEqualTo(ServiceRequestStatus.accepted);
        assertThat(service.complete(r.getId(), new ServiceRequestDecision(0, null), owner).status())
                .isEqualTo(ServiceRequestStatus.completed);
        assertThat(r.getCompletedAt()).isNotNull();
    }

    @Test
    void noSeCompletaSinAceptarAntes() {
        ServiceRequest r = request(ServiceRequestStatus.new_request);

        assertThatThrownBy(() -> service.complete(r.getId(), new ServiceRequestDecision(0, null), owner))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    void rechazarExigeMotivoYLoGuarda() {
        ServiceRequest r = request(ServiceRequestStatus.new_request);

        assertThatThrownBy(() -> service.reject(r.getId(), new ServiceRequestDecision(0, "  "), owner))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("motivo");

        ServiceRequestResponse response = service.reject(r.getId(), new ServiceRequestDecision(0, "No atiendo esa zona"), owner);
        assertThat(response.status()).isEqualTo(ServiceRequestStatus.rejected);
        assertThat(response.rejectionReason()).isEqualTo("No atiendo esa zona");
    }

    @Test
    void versionDistintaEsConflicto() {
        ServiceRequest r = request(ServiceRequestStatus.new_request);
        r.setVersion(2);

        assertThatThrownBy(() -> service.accept(r.getId(), new ServiceRequestDecision(1, null), owner))
                .isInstanceOf(ConflictException.class).hasMessageContaining("cambió");
    }

    @Test
    void tiendaSuspendidaSoloLectura() {
        ServiceRequest r = request(ServiceRequestStatus.new_request);
        shop.setStatus(BusinessStatus.suspended);

        assertThatThrownBy(() -> service.accept(r.getId(), new ServiceRequestDecision(0, null), owner))
                .isInstanceOf(ForbiddenException.class);
        // La bandeja sigue visible para el dueño.
        when(requestRepository.findByBusinessIdOrderByCreatedAtDesc(shop.getId())).thenReturn(List.of(r));
        assertThat(service.listForBusiness(shop.getId(), null, owner)).hasSize(1);
    }

    @Test
    void tiendaPausadaSiguePudiendoResponder() {
        ServiceRequest r = request(ServiceRequestStatus.new_request);
        shop.setStatus(BusinessStatus.paused);

        assertThat(service.accept(r.getId(), new ServiceRequestDecision(0, null), owner).status())
                .isEqualTo(ServiceRequestStatus.accepted);
    }

    @Test
    void soloElDuenoVeLaBandejaYResponde() {
        ServiceRequest r = request(ServiceRequestStatus.new_request);
        User stranger = user("otro@correo.cl");

        assertThatThrownBy(() -> service.listForBusiness(shop.getId(), null, stranger))
                .isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> service.accept(r.getId(), new ServiceRequestDecision(0, null), client))
                .isInstanceOf(ForbiddenException.class);
    }

    // ---------------------------------------------------------------- Apoyo

    private ServiceRequest request(ServiceRequestStatus status) {
        ServiceRequest r = ServiceRequest.builder().id(UUID.randomUUID()).business(shop).requester(client)
                .status(status).services(List.of("Pan amasado")).message("Necesito para el sábado")
                .requesterName("Cliente").requesterPhone("+56 9 1234 5678").requesterZone("Zona Centro")
                .createdAt(Instant.now()).build();
        lenient().when(requestRepository.findById(r.getId())).thenReturn(Optional.of(r));
        return r;
    }

    private static User user(String email) {
        return User.builder().id(UUID.randomUUID()).email(email).displayName(email).userType(UserType.buyer).build();
    }
}
