package com.directoriocristiano.service;

import com.directoriocristiano.dto.ContactUpdateRequest;
import com.directoriocristiano.dto.UserProfileResponse;
import com.directoriocristiano.model.entity.User;

public interface IProfileService {
    UserProfileResponse activateEntrepreneur(User user, boolean acceptAgreement);
    UserProfileResponse deactivateEntrepreneur(User user);

    /** Nombre, teléfono, zona y dirección de la cuenta (specs/003, FR-005). */
    UserProfileResponse updateContact(User user, ContactUpdateRequest request);
}
