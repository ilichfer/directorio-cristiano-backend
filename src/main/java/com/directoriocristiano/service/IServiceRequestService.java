package com.directoriocristiano.service;

import com.directoriocristiano.dto.ServiceRequestCreateRequest;
import com.directoriocristiano.dto.ServiceRequestDecision;
import com.directoriocristiano.dto.ServiceRequestResponse;
import com.directoriocristiano.model.entity.User;
import com.directoriocristiano.model.enums.ServiceRequestStatus;

import java.util.List;
import java.util.UUID;

/** Solicitudes de servicio de un cliente a una tienda (specs/003, US2 y US3). */
public interface IServiceRequestService {

    ServiceRequestResponse create(UUID businessId, ServiceRequestCreateRequest request, User requester);

    List<ServiceRequestResponse> listMine(User requester);

    ServiceRequestResponse cancel(UUID requestId, ServiceRequestDecision decision, User requester);

    List<ServiceRequestResponse> listForBusiness(UUID businessId, ServiceRequestStatus status, User owner);

    ServiceRequestResponse accept(UUID requestId, ServiceRequestDecision decision, User owner);

    ServiceRequestResponse reject(UUID requestId, ServiceRequestDecision decision, User owner);

    ServiceRequestResponse complete(UUID requestId, ServiceRequestDecision decision, User owner);
}
