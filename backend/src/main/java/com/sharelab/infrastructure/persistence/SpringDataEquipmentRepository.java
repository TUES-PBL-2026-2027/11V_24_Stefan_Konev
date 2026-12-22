package com.sharelab.infrastructure.persistence;

import com.sharelab.domain.model.Equipment;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

interface SpringDataEquipmentRepository extends JpaRepository<Equipment, Long>, JpaSpecificationExecutor<Equipment> {

    @Override
    @EntityGraph(attributePaths = {"category", "organization"})
    Optional<Equipment> findById(Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT e FROM Equipment e WHERE e.id = :id")
    Optional<Equipment> findByIdForUpdate(@Param("id") Long id);

    @EntityGraph(attributePaths = {"category", "organization"})
    List<Equipment> findByOrganizationIdOrderByCreatedAtDesc(Long organizationId);

    @Override
    @EntityGraph(attributePaths = {"category", "organization"})
    List<Equipment> findAll(Specification<Equipment> spec, Sort sort);
}
