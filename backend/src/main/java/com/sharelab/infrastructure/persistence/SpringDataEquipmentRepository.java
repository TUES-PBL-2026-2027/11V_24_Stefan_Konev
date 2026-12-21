package com.sharelab.infrastructure.persistence;

import com.sharelab.domain.model.Equipment;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

interface SpringDataEquipmentRepository extends JpaRepository<Equipment, Long>, JpaSpecificationExecutor<Equipment> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT e FROM Equipment e WHERE e.id = :id")
    Optional<Equipment> findByIdForUpdate(@Param("id") Long id);

    List<Equipment> findByOrganizationIdOrderByCreatedAtDesc(Long organizationId);

    @Query("""
            SELECT e
            FROM Equipment e
            WHERE e.status = com.sharelab.domain.model.EquipmentStatus.ACTIVE
              AND e.organization.active = true
              AND LOWER(e.name) LIKE :namePattern
              AND (:categoryId IS NULL OR e.category.id = :categoryId)
              AND (:organizationId IS NULL OR e.organization.id = :organizationId)
            ORDER BY e.createdAt DESC
            """)
    List<Equipment> findActiveByCriteria(
            @Param("namePattern") String namePattern,
            @Param("categoryId") Long categoryId,
            @Param("organizationId") Long organizationId
    );
}
