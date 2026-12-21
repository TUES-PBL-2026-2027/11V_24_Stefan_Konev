package com.sharelab.infrastructure.persistence;

import com.sharelab.domain.model.Organization;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

interface SpringDataOrganizationRepository extends JpaRepository<Organization, Long> {

    List<Organization> findByActiveTrueOrderByNameAsc();
}
