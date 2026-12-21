package com.sharelab.infrastructure.persistence;

import com.sharelab.domain.model.Organization;
import com.sharelab.domain.repository.OrganizationRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public class JpaOrganizationRepositoryAdapter implements OrganizationRepository {

    private final SpringDataOrganizationRepository springDataRepository;

    public JpaOrganizationRepositoryAdapter(SpringDataOrganizationRepository springDataRepository) {
        this.springDataRepository = springDataRepository;
    }

    @Override
    public Optional<Organization> findById(Long id) {
        return springDataRepository.findById(id);
    }

    @Override
    public List<Organization> findAllActive() {
        return springDataRepository.findByActiveTrueOrderByNameAsc();
    }

    @Override
    public List<Organization> findAll() {
        return springDataRepository.findAll();
    }

    @Override
    public Organization save(Organization organization) {
        return springDataRepository.save(organization);
    }

    @Override
    public boolean existsById(Long id) {
        return springDataRepository.existsById(id);
    }
}
