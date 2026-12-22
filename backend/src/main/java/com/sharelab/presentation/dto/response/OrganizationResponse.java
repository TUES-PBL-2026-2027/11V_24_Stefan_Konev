package com.sharelab.presentation.dto.response;

import com.sharelab.domain.model.Organization;
import com.sharelab.domain.model.OrganizationType;

import java.time.Instant;

public record OrganizationResponse(
        Long id,
        String name,
        OrganizationType type,
        String address,
        String contactEmail,
        String phone,
        boolean active,
        Instant createdAt
) {

    public static OrganizationResponse from(Organization organization) {
        return new OrganizationResponse(
                organization.getId(),
                organization.getName(),
                organization.getType(),
                organization.getAddress(),
                organization.getContactEmail(),
                organization.getPhone(),
                organization.isActive(),
                organization.getCreatedAt()
        );
    }
}
