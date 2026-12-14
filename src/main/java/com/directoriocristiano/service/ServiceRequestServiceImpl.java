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
import com.directoriocristiano.repository.BusinessRepository;
import com.directoriocristiano.repository.ServiceRequestRepository;
import com.directoriocristiano.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Reglas de las solicitudes de servicio (specs/003): quién puede enviar, ver y responder, y qué
 * transiciones de estado son válidas (FR-007 a FR-015).
 */
@Service
@RequiredArgsConstructor
public class ServiceRequestServiceImpl implements IServiceRequestService {

    static final String GENERAL_INQUIRY = "Consulta general";
    static final int MIN_MESSAGE = 10;
    static final int MAX_MESSAGE = 1000;

    private final ServiceRequestRepository requestRepository;
    private final BusinessRepository businessRepository;
    private final UserRepository userRepository;
    private final ContactDataValidator contactValidator;
    private final Clock clock;

    // ---------------------------------------------------------------- Cliente (US2)

    @Transactional
    public ServiceRequestResponse create(UUID businessId, ServiceRequestCreateRequest request, User principal) {
        Business business = businessRepository.findById(businessId)
                .filter(b -> b.getStatus() == BusinessStatus.published)
                .orElseThrow(() -> new ResourceNotFoundException("Negocio", "id", businessId));
        User requester = reload(principal);

        if (isOwner(business, requester)) {
            throw new ForbiddenException("No puedes solicitar servicios a tu propia tienda.");
        }
        String phone;
        String zone;
        try {
            phone = contactValidator.phone(requester.getPhone());
            zone = contactValidator.zone(requester.getZone());
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Completa tu teléfono y zona en Mis datos para enviar solicitudes.");
        }

        String message = ContactDataValidator.trimToNull(request.message());
        if (message == null || message.length() < MIN_MESSAGE || message.length() > MAX_MESSAGE) {
            throw new IllegalArgumentException(
                    "Cuéntale a la tienda qué necesitas (entre " + MIN_MESSAGE + " y " + MAX_MESSAGE + " caracteres).");
        }
        if (request.preferredDate() != null && request.preferredDate().isBefore(LocalDate.now(clock))) {
            throw new IllegalArgumentException("La fecha preferida no puede ser anterior a hoy.");
        }
        List<String> services = serviceNames(business, request.serviceIds());

        requestRepository.findFirstByBusinessIdAndRequesterIdAndStatus(
                        business.getId(), requester.getId(), ServiceRequestStatus.new_request)
                .ifPresent(existing -> {
                    throw new ConflictException("Ya tienes una solicitud nueva en esta tienda.",
                            ServiceRequestResponse.from(existing));
                });

        ServiceRequest toSave = ServiceRequest.builder()
                .business(business)
                .requester(requester)
                .status(ServiceRequestStatus.new_request)
                .services(services)
                .message(message)
                .preferredDate(request.preferredDate())
                .requesterName(requester.getDisplayName())
                .requesterPhone(phone)
                .requesterZone(zone)
                .requesterAddress(requester.getAddress())
                .createdAt(Instant.now(clock))
                .build();
        try {
            return ServiceRequestResponse.from(requestRepository.saveAndFlush(toSave));
        } catch (DataIntegrityViolationException e) {
            // Dos envíos simultáneos: el índice único parcial deja pasar solo uno (R4).
            throw new ConflictException("Ya tienes una solicitud nueva en esta tienda.");
        }
    }

    @Transactional(readOnly = true)
    public List<ServiceRequestResponse> listMine(User requester) {
        return requestRepository.findByRequesterIdOrderByCreatedAtDesc(requester.getId()).stream()
                .map(ServiceRequestResponse::from)
                .toList();
    }

    @Transactional
    public ServiceRequestResponse cancel(UUID requestId, ServiceRequestDecision decision, User requester) {
        ServiceRequest request = find(requestId);
        if (!request.getRequester().getId().equals(requester.getId())) {
            throw new ForbiddenException("Solo quien envió la solicitud puede cancelarla.");
        }
        checkVersion(request, decision);
        requireStatus(request, ServiceRequestStatus.new_request, "Esta solicitud ya no se puede cancelar.");
        request.setStatus(ServiceRequestStatus.cancelled);
        request.setRespondedAt(Instant.now(clock));
        return ServiceRequestResponse.from(requestRepository.saveAndFlush(request));
    }

    // ---------------------------------------------------------------- Dueño de la tienda (US3)

    @Transactional(readOnly = true)
    public List<ServiceRequestResponse> listForBusiness(UUID businessId, ServiceRequestStatus status, User owner) {
        Business business = businessRepository.findById(businessId)
                .orElseThrow(() -> new ResourceNotFoundException("Negocio", "id", businessId));
        if (!isOwner(business, owner)) {
            throw new ForbiddenException("Solo el dueño de la tienda puede ver sus solicitudes.");
        }
        List<ServiceRequest> requests = status == null
                ? requestRepository.findByBusinessIdOrderByCreatedAtDesc(businessId)
                : requestRepository.findByBusinessIdAndStatusOrderByCreatedAtDesc(businessId, status);
        return requests.stream().map(ServiceRequestResponse::from).toList();
    }

    @Transactional
    public ServiceRequestResponse accept(UUID requestId, ServiceRequestDecision decision, User owner) {
        ServiceRequest request = findForOwnerAction(requestId, owner);
        checkVersion(request, decision);
        requireStatus(request, ServiceRequestStatus.new_request, "Esta solicitud ya no se puede aceptar.");
        request.setStatus(ServiceRequestStatus.accepted);
        request.setRespondedAt(Instant.now(clock));
        return ServiceRequestResponse.from(requestRepository.saveAndFlush(request));
    }

    @Transactional
    public ServiceRequestResponse reject(UUID requestId, ServiceRequestDecision decision, User owner) {
        ServiceRequest request = findForOwnerAction(requestId, owner);
        String reason = decision == null ? null : ContactDataValidator.trimToNull(decision.reason());
        if (reason == null) {
            throw new IllegalArgumentException("Escribe el motivo del rechazo; el cliente lo verá.");
        }
        checkVersion(request, decision);
        requireStatus(request, ServiceRequestStatus.new_request, "Esta solicitud ya no se puede rechazar.");
        request.setStatus(ServiceRequestStatus.rejected);
        request.setRejectionReason(reason);
        request.setRespondedAt(Instant.now(clock));
        return ServiceRequestResponse.from(requestRepository.saveAndFlush(request));
    }

    @Transactional
    public ServiceRequestResponse complete(UUID requestId, ServiceRequestDecision decision, User owner) {
        ServiceRequest request = findForOwnerAction(requestId, owner);
        checkVersion(request, decision);
        requireStatus(request, ServiceRequestStatus.accepted, "Solo una solicitud aceptada se puede marcar como completada.");
        request.setStatus(ServiceRequestStatus.completed);
        request.setCompletedAt(Instant.now(clock));
        return ServiceRequestResponse.from(requestRepository.saveAndFlush(request));
    }

    // ---------------------------------------------------------------- Apoyo

    /** Dueño de la tienda y tienda no suspendida (FR-014: suspendida = solo lectura). */
    private ServiceRequest findForOwnerAction(UUID requestId, User owner) {
        ServiceRequest request = find(requestId);
        Business business = request.getBusiness();
        if (!isOwner(business, owner)) {
            throw new ForbiddenException("Solo el dueño de la tienda puede responder esta solicitud.");
        }
        if (business.getStatus() == BusinessStatus.suspended) {
            throw new ForbiddenException("La tienda está suspendida: puedes ver sus solicitudes, pero no responderlas.");
        }
        return request;
    }

    /**
     * Nombres de los servicios elegidos, en el orden del catálogo. Sin catálogo, "Consulta
     * general"; con catálogo, al menos uno y todos de esta tienda.
     */
    private List<String> serviceNames(Business business, List<UUID> serviceIds) {
        List<ServiceItem> catalog = business.getServices() == null ? List.of() : business.getServices();
        Set<UUID> chosen = serviceIds == null ? Set.of() : new LinkedHashSet<>(serviceIds);
        if (catalog.isEmpty()) {
            if (!chosen.isEmpty()) {
                throw new IllegalArgumentException("Elige solo servicios de esta tienda.");
            }
            return List.of(GENERAL_INQUIRY);
        }
        if (chosen.isEmpty()) {
            throw new IllegalArgumentException("Elige al menos un servicio.");
        }
        Map<UUID, ServiceItem> byId = catalog.stream()
                .collect(Collectors.toMap(ServiceItem::getId, Function.identity()));
        if (!byId.keySet().containsAll(chosen)) {
            throw new IllegalArgumentException("Elige solo servicios de esta tienda.");
        }
        List<String> names = new ArrayList<>();
        for (ServiceItem item : catalog) {
            if (chosen.contains(item.getId())) {
                names.add(item.getName());
            }
        }
        return names;
    }

    private void checkVersion(ServiceRequest request, ServiceRequestDecision decision) {
        Integer expected = decision == null ? null : decision.expectedVersion();
        if (expected != null && expected != request.getVersion()) {
            throw new ConflictException("La solicitud cambió mientras la mirabas.", ServiceRequestResponse.from(request));
        }
    }

    private void requireStatus(ServiceRequest request, ServiceRequestStatus expected, String message) {
        if (request.getStatus() != expected) {
            throw new ConflictException(message, ServiceRequestResponse.from(request));
        }
    }

    private ServiceRequest find(UUID requestId) {
        return requestRepository.findById(requestId)
                .orElseThrow(() -> new ResourceNotFoundException("Solicitud", "id", requestId));
    }

    private boolean isOwner(Business business, User user) {
        return user != null && business.getOwner() != null && business.getOwner().getId().equals(user.getId());
    }

    private User reload(User principal) {
        return userRepository.findById(principal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Usuario", "id", principal.getId()));
    }
}
