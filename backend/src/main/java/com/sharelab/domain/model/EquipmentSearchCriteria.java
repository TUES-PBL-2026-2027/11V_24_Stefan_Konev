package com.sharelab.domain.model;

/**
 * Value object encapsulating optional, combinable equipment search filters.
 */
public record EquipmentSearchCriteria(
        String name,
        Long categoryId,
        Long organizationId
) {
}
