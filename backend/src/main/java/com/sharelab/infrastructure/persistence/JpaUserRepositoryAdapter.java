package com.sharelab.infrastructure.persistence;

import com.sharelab.domain.model.User;
import com.sharelab.domain.model.UserRole;
import com.sharelab.domain.repository.UserRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public class JpaUserRepositoryAdapter implements UserRepository {

    private final SpringDataUserRepository springDataRepository;

    public JpaUserRepositoryAdapter(SpringDataUserRepository springDataRepository) {
        this.springDataRepository = springDataRepository;
    }

    @Override
    public Optional<User> findById(Long id) {
        return springDataRepository.findById(id);
    }

    @Override
    public Optional<User> findByIdWithOrganization(Long id) {
        return springDataRepository.findByIdWithOrganization(id);
    }

    @Override
    public Optional<User> findByEmailIgnoreCase(String email) {
        return springDataRepository.findByEmailIgnoreCase(email);
    }

    @Override
    public boolean existsByEmailIgnoreCase(String email) {
        return springDataRepository.existsByEmailIgnoreCase(email);
    }

    @Override
    public List<User> findByOrganizationId(Long organizationId) {
        return springDataRepository.findByOrganizationIdOrderByFullNameAsc(organizationId);
    }

    @Override
    public boolean existsByOrganizationIdAndRole(Long organizationId, UserRole role) {
        return springDataRepository.existsByOrganizationIdAndRole(organizationId, role);
    }

    @Override
    public User save(User user) {
        return springDataRepository.save(user);
    }
}
