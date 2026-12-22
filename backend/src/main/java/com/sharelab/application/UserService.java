package com.sharelab.application;

import com.sharelab.domain.exception.ConflictException;
import com.sharelab.domain.exception.ForbiddenOperationException;
import com.sharelab.domain.exception.ResourceNotFoundException;
import com.sharelab.domain.model.User;
import com.sharelab.domain.model.UserRole;
import com.sharelab.domain.repository.UserRepository;
import com.sharelab.presentation.dto.request.CreateMemberRequest;
import com.sharelab.presentation.dto.response.UserResponse;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

@Service
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public UserService(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional(readOnly = true)
    public List<UserResponse> listOwnOrganizationUsers(Long actingAdminId) {
        User admin = requireActiveOrgAdmin(actingAdminId);
        return userRepository.findByOrganizationId(admin.getOrganization().getId()).stream()
                .map(UserResponse::from)
                .toList();
    }

    @Transactional
    public UserResponse createMember(Long actingAdminId, CreateMemberRequest request) {
        User admin = requireActiveOrgAdmin(actingAdminId);
        String normalizedEmail = request.email().trim().toLowerCase(Locale.ROOT);

        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new ConflictException("A user with this email already exists.");
        }

        String encodedPassword = passwordEncoder.encode(request.password());
        User member = new User(
                request.fullName(),
                normalizedEmail,
                encodedPassword,
                UserRole.MEMBER,
                admin.getOrganization()
        );
        User saved = userRepository.save(member);
        return UserResponse.from(saved);
    }

    @Transactional
    public UserResponse deactivateMember(Long actingAdminId, Long targetUserId) {
        User admin = requireActiveOrgAdmin(actingAdminId);
        if (admin.getId().equals(targetUserId)) {
            throw new ForbiddenOperationException("Administrators cannot deactivate their own account.");
        }

        User target = requireManageableOwnOrgMember(admin, targetUserId);
        target.deactivate();
        User saved = userRepository.save(target);
        return UserResponse.from(saved);
    }

    @Transactional
    public UserResponse reactivateMember(Long actingAdminId, Long targetUserId) {
        User admin = requireActiveOrgAdmin(actingAdminId);
        if (admin.getId().equals(targetUserId)) {
            throw new ForbiddenOperationException("Administrators cannot reactivate their own account.");
        }

        User target = requireManageableOwnOrgMember(admin, targetUserId);
        target.reactivate();
        User saved = userRepository.save(target);
        return UserResponse.from(saved);
    }

    private User requireActiveOrgAdmin(Long actingAdminId) {
        User user = userRepository.findByIdWithOrganization(actingAdminId)
                .orElseThrow(() -> new ResourceNotFoundException("Acting user not found."));

        if (!user.isActive() || !user.getOrganization().isActive()) {
            throw new ForbiddenOperationException("Your account or organization is inactive.");
        }

        if (!user.isOrgAdmin()) {
            throw new ForbiddenOperationException("Only an organization administrator can perform this action.");
        }

        return user;
    }

    private User requireManageableOwnOrgMember(User admin, Long targetUserId) {
        User target = userRepository.findByIdWithOrganization(targetUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Target user not found."));

        if (!target.belongsToOrganization(admin.getOrganization().getId())) {
            throw new ForbiddenOperationException("You can only manage members belonging to your own organization.");
        }

        if (target.isOrgAdmin()) {
            throw new ForbiddenOperationException("Organization administrator accounts cannot be modified here.");
        }

        return target;
    }
}
