package com.sharelab.presentation.dto.response;

import com.sharelab.domain.model.Organization;
import com.sharelab.domain.model.OrganizationType;

public record OrganizationSummaryResponse(
        Long id,
        String name,
        OrganizationType type
) {

    public static OrganizationSummaryResponse from(Organization organization) {
        return new OrganizationSummaryResponse(
                organization.getId(),
                organization.getName(),
                organization.getType()
        );
    }
}
