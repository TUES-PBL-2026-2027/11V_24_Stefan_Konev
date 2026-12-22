package com.sharelab.application;

import com.sharelab.domain.exception.ForbiddenOperationException;
import com.sharelab.domain.exception.ResourceNotFoundException;
import com.sharelab.domain.model.Organization;
import com.sharelab.domain.model.User;
import com.sharelab.domain.repository.OrganizationRepository;
import com.sharelab.domain.repository.UserRepository;
import com.sharelab.presentation.dto.request.UpdateOrganizationRequest;
import com.sharelab.presentation.dto.response.OrganizationResponse;
import com.sharelab.presentation.dto.response.OrganizationSummaryResponse;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class OrganizationService {

    private final OrganizationRepository organizationRepository;
    private final UserRepository userRepository;

    public OrganizationService(
            OrganizationRepository organizationRepository,
            UserRepository userRepository
    ) {
        this.organizationRepository = organizationRepository;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public List<OrganizationSummaryResponse> listActiveOrganizations() {
        return organizationRepository.findAllActive().stream()
                .map(OrganizationSummaryResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public OrganizationResponse getOwnOrganization(Long actingAdminId) {
        User admin = requireActiveOrgAdmin(actingAdminId);
        return OrganizationResponse.from(admin.getOrganization());
    }

    @Transactional
    public OrganizationResponse updateOwnOrganization(Long actingAdminId, UpdateOrganizationRequest request) {
        User admin = requireActiveOrgAdmin(actingAdminId);
        Organization organization = admin.getOrganization();
        organization.updateProfile(
                request.name(),
                request.type(),
                request.address(),
                request.contactEmail(),
                request.phone()
        );
        Organization saved = organizationRepository.save(organization);
        return OrganizationResponse.from(saved);
    }

    private User requireActiveOrgAdmin(Long actingAdminId) {
        User user = userRepository.findByIdWithOrganization(actingAdminId)
                .orElseThrow(() -> new ResourceNotFoundException("Acting user not found."));

        if (!user.isActive() || !user.getOrganization().isActive()) {
            throw new ForbiddenOperationException("Your account or organization is inactive.");
        }

        if (!user.isOrgAdmin()) {
            throw new ForbiddenOperationException("Only an organization administrator can perform this action.");
        }

        return user;
    }
}
