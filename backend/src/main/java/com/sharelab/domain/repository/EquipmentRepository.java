package com.sharelab.domain.repository;

import com.sharelab.domain.model.Equipment;
import com.sharelab.domain.model.EquipmentSearchCriteria;

import java.util.List;
import java.util.Optional;

public interface EquipmentRepository {

    Optional<Equipment> findById(Long id);

    /**
     * Loads the equipment row with a pessimistic write lock (SELECT ... FOR UPDATE)
     * to serialize concurrent reservation approvals for the same physical device.
     */
    Optional<Equipment> findByIdForUpdate(Long id);

    List<Equipment> findByOrganizationId(Long organizationId);

    List<Equipment> findActiveByCriteria(EquipmentSearchCriteria criteria);

    Equipment save(Equipment equipment);
}
