package com.sharelab.infrastructure.persistence;

import com.sharelab.domain.model.Equipment;
import com.sharelab.domain.model.EquipmentSearchCriteria;
import com.sharelab.domain.model.EquipmentStatus;
import org.springframework.data.jpa.domain.Specification;

import java.util.Locale;

/**
 * Composable JPA Specifications implementing the Specification Pattern for
 * dynamic, combinable equipment search with mandatory active-status rules.
 */
public final class EquipmentSpecifications {

    private EquipmentSpecifications() {
        // Utility class
    }

    public static Specification<Equipment> isActive() {
        return (root, query, cb) -> cb.equal(root.get("status"), EquipmentStatus.ACTIVE);
    }

    public static Specification<Equipment> hasActiveOrganization() {
        return (root, query, cb) -> cb.isTrue(root.get("organization").get("active"));
    }

    public static Specification<Equipment> nameContains(String name) {
        if (name == null || name.isBlank()) {
            return null;
        }
        String escaped = escapeLikePattern(name.trim().toLowerCase(Locale.ROOT));
        String pattern = "%" + escaped + "%";
        return (root, query, cb) -> cb.like(cb.lower(root.get("name")), pattern, '\\');
    }

    public static Specification<Equipment> hasCategory(Long categoryId) {
        if (categoryId == null) {
            return null;
        }
        return (root, query, cb) -> cb.equal(root.get("category").get("id"), categoryId);
    }

    public static Specification<Equipment> hasOrganization(Long organizationId) {
        if (organizationId == null) {
            return null;
        }
        return (root, query, cb) -> cb.equal(root.get("organization").get("id"), organizationId);
    }

    public static Specification<Equipment> fromCriteria(EquipmentSearchCriteria criteria) {
        Specification<Equipment> spec = isActive().and(hasActiveOrganization());
        if (criteria == null) {
            return spec;
        }
        return spec
                .and(nameContains(criteria.name()))
                .and(hasCategory(criteria.categoryId()))
                .and(hasOrganization(criteria.organizationId()));
    }

    private static String escapeLikePattern(String value) {
        return value
                .replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
    }
}
