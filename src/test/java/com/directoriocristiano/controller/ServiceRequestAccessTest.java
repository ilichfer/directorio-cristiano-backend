package com.directoriocristiano.controller;

import com.directoriocristiano.config.ClockConfig;
import com.directoriocristiano.config.SecurityConfig;
import com.directoriocristiano.model.entity.Business;
import com.directoriocristiano.model.entity.ServiceRequest;
import com.directoriocristiano.model.entity.User;
import com.directoriocristiano.model.enums.BusinessStatus;
import com.directoriocristiano.model.enums.ServiceRequestStatus;
import com.directoriocristiano.model.enums.UserType;
import com.directoriocristiano.repository.BusinessRepository;
import com.directoriocristiano.repository.ServiceRequestRepository;
import com.directoriocristiano.repository.UserRepository;
import com.directoriocristiano.repository.ZoneRepository;
import com.directoriocristiano.security.JwtProvider;
import com.directoriocristiano.service.ContactDataValidator;
import com.directoriocristiano.service.ServiceRequestServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * La bandeja de solicitudes tiene datos de contacto de clientes: solo la ve el dueño de la tienda
 * (FR-013, SC-004). Cubre también que la ruta no quede pública por el permitAll de
 * GET /businesses/** (R6).
 */
@WebMvcTest(ServiceRequestController.class)
@Import({SecurityConfig.class, ServiceRequestServiceImpl.class, ContactDataValidator.class, ClockConfig.class})
class ServiceRequestAccessTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ServiceRequestRepository requestRepository;
    @MockitoBean
    private BusinessRepository businessRepository;
    @MockitoBean
    private UserRepository userRepository;
    @MockitoBean
    private ZoneRepository zoneRepository;
    @MockitoBean
    private JwtProvider jwtProvider;

    private User owner;
    private User stranger;
    private Business shop;

    @BeforeEach
    void setUp() {
        owner = user("duena@correo.cl");
        stranger = user("otro@correo.cl");
        User client = user("cliente@correo.cl");
        shop = Business.builder().id(UUID.randomUUID()).owner(owner).name("Pan y Sazón")
                .status(BusinessStatus.published).build();
        ServiceRequest request = ServiceRequest.builder().id(UUID.randomUUID()).business(shop).requester(client)
                .status(ServiceRequestStatus.new_request).services(List.of("Pan amasado"))
                .message("Necesito para el sábado").requesterName("Cliente").requesterPhone("+56 9 1234 5678")
                .requesterZone("Zona Centro").createdAt(Instant.now()).build();

        when(businessRepository.findById(shop.getId())).thenReturn(Optional.of(shop));
        when(requestRepository.findByBusinessIdOrderByCreatedAtDesc(shop.getId())).thenReturn(List.of(request));
    }

    @Test
    void sinSesionLaBandejaNoEsPublica() throws Exception {
        mockMvc.perform(get("/api/v1/businesses/{id}/service-requests", shop.getId()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void otroUsuarioNoVeLosDatosDeLosClientes() throws Exception {
        mockMvc.perform(get("/api/v1/businesses/{id}/service-requests", shop.getId()).with(as(stranger)))
                .andExpect(status().isForbidden());
    }

    @Test
    void elDuenoVeLaBandejaConLosDatosDelCliente() throws Exception {
        mockMvc.perform(get("/api/v1/businesses/{id}/service-requests", shop.getId()).with(as(owner)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].status").value("new"))
                .andExpect(jsonPath("$[0].requester.phone").value("+56 9 1234 5678"));
    }

    @Test
    void misSolicitudesRequiereSesion() throws Exception {
        mockMvc.perform(get("/api/v1/service-requests/mine")).andExpect(status().isUnauthorized());
    }

    private RequestPostProcessor as(User user) {
        return authentication(new UsernamePasswordAuthenticationToken(
                user, null, List.of(new SimpleGrantedAuthority("ROLE_CLIENT"))));
    }

    private static User user(String email) {
        return User.builder().id(UUID.randomUUID()).email(email).displayName(email).userType(UserType.buyer).build();
    }
}
