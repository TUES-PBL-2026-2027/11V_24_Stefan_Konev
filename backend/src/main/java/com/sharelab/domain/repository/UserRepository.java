package com.sharelab.domain.repository;

import com.sharelab.domain.model.User;
import com.sharelab.domain.model.UserRole;

import java.util.List;
import java.util.Optional;

public interface UserRepository {

    Optional<User> findById(Long id);

    Optional<User> findByIdWithOrganization(Long id);

    Optional<User> findByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCase(String email);

    List<User> findByOrganizationId(Long organizationId);

    boolean existsByOrganizationIdAndRole(Long organizationId, UserRole role);

    User save(User user);
}
