package com.sharelab.infrastructure.persistence;

import com.sharelab.domain.model.Equipment;
import com.sharelab.domain.model.EquipmentSearchCriteria;
import com.sharelab.domain.repository.EquipmentRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

@Repository
public class JpaEquipmentRepositoryAdapter implements EquipmentRepository {

    private final SpringDataEquipmentRepository springDataRepository;

    public JpaEquipmentRepositoryAdapter(SpringDataEquipmentRepository springDataRepository) {
        this.springDataRepository = springDataRepository;
    }

    @Override
    public Optional<Equipment> findById(Long id) {
        return springDataRepository.findById(id);
    }

    @Override
    public Optional<Equipment> findByIdForUpdate(Long id) {
        return springDataRepository.findByIdForUpdate(id);
    }

    @Override
    public List<Equipment> findByOrganizationId(Long organizationId) {
        return springDataRepository.findByOrganizationIdOrderByCreatedAtDesc(organizationId);
    }

    @Override
    public List<Equipment> findActiveByCriteria(EquipmentSearchCriteria criteria) {
        // Refactored to composable JPA Specifications (EquipmentSpecifications) in Milestone 5.
        String namePattern = (criteria != null && criteria.name() != null && !criteria.name().isBlank())
                ? "%" + criteria.name().trim().toLowerCase(Locale.ROOT) + "%"
                : "%";
        Long categoryId = criteria != null ? criteria.categoryId() : null;
        Long organizationId = criteria != null ? criteria.organizationId() : null;
        return springDataRepository.findActiveByCriteria(namePattern, categoryId, organizationId);
    }

    @Override
    public Equipment save(Equipment equipment) {
        return springDataRepository.save(equipment);
    }
}
