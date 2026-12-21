package com.sharelab.infrastructure.persistence;

import com.sharelab.domain.model.User;
import com.sharelab.domain.model.UserRole;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

interface SpringDataUserRepository extends JpaRepository<User, Long> {

    Optional<User> findByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCase(String email);

    List<User> findByOrganizationIdOrderByFullNameAsc(Long organizationId);

    boolean existsByOrganizationIdAndRole(Long organizationId, UserRole role);
}
