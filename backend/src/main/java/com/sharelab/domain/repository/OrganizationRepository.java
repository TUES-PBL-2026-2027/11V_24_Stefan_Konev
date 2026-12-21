package com.sharelab.domain.repository;

import com.sharelab.domain.model.Organization;

import java.util.List;
import java.util.Optional;

public interface OrganizationRepository {

    Optional<Organization> findById(Long id);

    List<Organization> findAllActive();

    List<Organization> findAll();

    Organization save(Organization organization);

    boolean existsById(Long id);
}
