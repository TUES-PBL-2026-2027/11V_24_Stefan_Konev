package com.sharelab.presentation.dto.response;

import com.sharelab.domain.model.Equipment;
import com.sharelab.domain.model.EquipmentCondition;
import com.sharelab.domain.model.EquipmentStatus;
import com.sharelab.domain.model.OrganizationType;

import java.time.Instant;

public record EquipmentResponse(
        Long id,
        String name,
        String description,
        String model,
        EquipmentCondition condition,
        EquipmentStatus status,
        Long categoryId,
        String categoryName,
        Long organizationId,
        String organizationName,
        OrganizationType organizationType,
        Instant createdAt
) {

    public static EquipmentResponse from(Equipment equipment) {
        return new EquipmentResponse(
                equipment.getId(),
                equipment.getName(),
                equipment.getDescription(),
                equipment.getModel(),
                equipment.getCondition(),
                equipment.getStatus(),
                equipment.getCategory().getId(),
                equipment.getCategory().getName(),
                equipment.getOrganization().getId(),
                equipment.getOrganization().getName(),
                equipment.getOrganization().getType(),
                equipment.getCreatedAt()
        );
    }
}
