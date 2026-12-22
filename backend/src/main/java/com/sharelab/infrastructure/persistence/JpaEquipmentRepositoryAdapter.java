package com.sharelab.infrastructure.persistence;

import com.sharelab.domain.model.Equipment;
import com.sharelab.domain.model.EquipmentSearchCriteria;
import com.sharelab.domain.repository.EquipmentRepository;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public class JpaEquipmentRepositoryAdapter implements EquipmentRepository {

    private static final Sort DEFAULT_SORT = Sort.by(Sort.Direction.DESC, "createdAt");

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
        return springDataRepository.findAll(
                EquipmentSpecifications.fromCriteria(criteria),
                DEFAULT_SORT
        );
    }

    @Override
    public Equipment save(Equipment equipment) {
        return springDataRepository.save(equipment);
    }
}
