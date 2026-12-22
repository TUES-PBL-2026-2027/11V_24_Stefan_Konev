package com.sharelab;

import com.sharelab.domain.model.Category;
import com.sharelab.domain.model.Equipment;
import com.sharelab.domain.model.EquipmentCondition;
import com.sharelab.domain.model.EquipmentStatus;
import com.sharelab.domain.model.Organization;
import com.sharelab.domain.model.OrganizationType;
import com.sharelab.domain.model.Reservation;
import com.sharelab.domain.model.User;
import com.sharelab.domain.model.UserRole;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.time.LocalDate;

/**
 * Shared test fixture factory using {@link ReflectionTestUtils} so unit and slice tests
 * exercise real domain entities without polluting production code with public ID setters.
 */
public final class TestFixtures {

    public static final Instant DEFAULT_TIMESTAMP = Instant.parse("2026-12-01T10:00:00Z");

    private TestFixtures() {
        // Utility class
    }

    public static Organization organization(Long id, String name, OrganizationType type, boolean active) {
        Organization org = new Organization(
                name,
                type,
                "123 Innovation Way",
                "contact@example.edu",
                "+359 2 555 0100"
        );
        ReflectionTestUtils.setField(org, "id", id);
        ReflectionTestUtils.setField(org, "createdAt", DEFAULT_TIMESTAMP);
        if (!active) {
            org.deactivate();
        }
        return org;
    }

    public static User user(
            Long id,
            String fullName,
            String email,
            UserRole role,
            Organization org,
            boolean active
    ) {
        User user = new User(
                fullName,
                email,
                "$2a$10$hashedPasswordPlaceholderValueForTestingOnly",
                role,
                org
        );
        ReflectionTestUtils.setField(user, "id", id);
        ReflectionTestUtils.setField(user, "createdAt", DEFAULT_TIMESTAMP);
        if (!active) {
            user.deactivate();
        }
        return user;
    }

    public static Category category(Long id, String name) {
        Category category = new Category(name);
        ReflectionTestUtils.setField(category, "id", id);
        return category;
    }

    public static Equipment equipment(
            Long id,
            String name,
            Category category,
            Organization org,
            EquipmentStatus status
    ) {
        Equipment equipment = new Equipment(
                name,
                "Detailed description for " + name,
                "Model-X",
                EquipmentCondition.VERY_GOOD,
                category,
                org
        );
        ReflectionTestUtils.setField(equipment, "id", id);
        ReflectionTestUtils.setField(equipment, "createdAt", DEFAULT_TIMESTAMP);
        if (status == EquipmentStatus.INACTIVE) {
            equipment.deactivate();
        }
        return equipment;
    }

    public static Reservation reservation(
            Long id,
            Equipment equipment,
            User requester,
            LocalDate startDate,
            LocalDate endDate,
            String requestNote
    ) {
        Reservation reservation = new Reservation(
                equipment,
                requester,
                startDate,
                endDate,
                requestNote
        );
        ReflectionTestUtils.setField(reservation, "id", id);
        ReflectionTestUtils.setField(reservation, "createdAt", DEFAULT_TIMESTAMP);
        return reservation;
    }
}
