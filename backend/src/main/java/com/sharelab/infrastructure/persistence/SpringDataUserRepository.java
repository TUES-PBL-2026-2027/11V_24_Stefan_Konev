package com.sharelab.infrastructure.persistence;

import com.sharelab.domain.model.User;
import com.sharelab.domain.model.UserRole;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

interface SpringDataUserRepository extends JpaRepository<User, Long> {

    @Query("SELECT u FROM User u JOIN FETCH u.organization WHERE u.id = :id")
    Optional<User> findByIdWithOrganization(@Param("id") Long id);

    @EntityGraph(attributePaths = "organization")
    Optional<User> findByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCase(String email);

    @EntityGraph(attributePaths = "organization")
    List<User> findByOrganizationIdOrderByFullNameAsc(Long organizationId);

    boolean existsByOrganizationIdAndRole(Long organizationId, UserRole role);
}
