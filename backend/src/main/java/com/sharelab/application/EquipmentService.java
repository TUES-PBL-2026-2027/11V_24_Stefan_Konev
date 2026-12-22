package com.sharelab.application;

import com.sharelab.domain.exception.ForbiddenOperationException;
import com.sharelab.domain.exception.ResourceNotFoundException;
import com.sharelab.domain.model.Category;
import com.sharelab.domain.model.Equipment;
import com.sharelab.domain.model.EquipmentSearchCriteria;
import com.sharelab.domain.model.User;
import com.sharelab.domain.repository.CategoryRepository;
import com.sharelab.domain.repository.EquipmentRepository;
import com.sharelab.domain.repository.UserRepository;
import com.sharelab.presentation.dto.request.CreateEquipmentRequest;
import com.sharelab.presentation.dto.request.UpdateEquipmentRequest;
import com.sharelab.presentation.dto.response.EquipmentResponse;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class EquipmentService {

    private final EquipmentRepository equipmentRepository;
    private final CategoryRepository categoryRepository;
    private final UserRepository userRepository;

    public EquipmentService(
            EquipmentRepository equipmentRepository,
            CategoryRepository categoryRepository,
            UserRepository userRepository
    ) {
        this.equipmentRepository = equipmentRepository;
        this.categoryRepository = categoryRepository;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public List<EquipmentResponse> searchActiveEquipment(EquipmentSearchCriteria criteria) {
        return equipmentRepository.findActiveByCriteria(criteria).stream()
                .map(EquipmentResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<EquipmentResponse> listOwnOrganizationEquipment(Long actingAdminId) {
        User admin = requireActiveOrgAdmin(actingAdminId);
        return equipmentRepository.findByOrganizationId(admin.getOrganization().getId()).stream()
                .map(EquipmentResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public EquipmentResponse getEquipmentById(Long actingUserId, Long equipmentId) {
        requireActiveUser(actingUserId);
        Equipment equipment = equipmentRepository.findById(equipmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Equipment not found."));

        if (!equipment.getOrganization().isActive()) {
            throw new ResourceNotFoundException("Equipment not found.");
        }

        return EquipmentResponse.from(equipment);
    }

    @Transactional
    public EquipmentResponse createEquipment(Long actingUserId, CreateEquipmentRequest request) {
        User user = requireActiveUser(actingUserId);
        Category category = categoryRepository.findById(request.categoryId())
                .orElseThrow(() -> new ResourceNotFoundException("Category not found."));

        Equipment equipment = new Equipment(
                request.name(),
                request.description(),
                request.model(),
                request.condition(),
                category,
                user.getOrganization()
        );
        Equipment saved = equipmentRepository.save(equipment);
        return EquipmentResponse.from(saved);
    }

    @Transactional
    public EquipmentResponse updateEquipment(
            Long actingAdminId,
            Long equipmentId,
            UpdateEquipmentRequest request
    ) {
        User admin = requireActiveOrgAdmin(actingAdminId);
        Equipment equipment = requireOwnOrganizationEquipment(admin, equipmentId);
        Category category = categoryRepository.findById(request.categoryId())
                .orElseThrow(() -> new ResourceNotFoundException("Category not found."));

        equipment.updateDetails(
                request.name(),
                request.description(),
                request.model(),
                request.condition(),
                category
        );
        Equipment saved = equipmentRepository.save(equipment);
        return EquipmentResponse.from(saved);
    }

    @Transactional
    public EquipmentResponse deactivateEquipment(Long actingAdminId, Long equipmentId) {
        User admin = requireActiveOrgAdmin(actingAdminId);
        Equipment equipment = requireOwnOrganizationEquipment(admin, equipmentId);
        equipment.deactivate();
        Equipment saved = equipmentRepository.save(equipment);
        return EquipmentResponse.from(saved);
    }

    @Transactional
    public EquipmentResponse reactivateEquipment(Long actingAdminId, Long equipmentId) {
        User admin = requireActiveOrgAdmin(actingAdminId);
        Equipment equipment = requireOwnOrganizationEquipment(admin, equipmentId);
        equipment.reactivate();
        Equipment saved = equipmentRepository.save(equipment);
        return EquipmentResponse.from(saved);
    }

    private User requireActiveUser(Long userId) {
        User user = userRepository.findByIdWithOrganization(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Acting user not found."));

        if (!user.isActive() || !user.getOrganization().isActive()) {
            throw new ForbiddenOperationException("Your account or organization is inactive.");
        }

        return user;
    }

    private User requireActiveOrgAdmin(Long actingAdminId) {
        User user = requireActiveUser(actingAdminId);
        if (!user.isOrgAdmin()) {
            throw new ForbiddenOperationException("Only an organization administrator can perform this action.");
        }
        return user;
    }

    private Equipment requireOwnOrganizationEquipment(User admin, Long equipmentId) {
        Equipment equipment = equipmentRepository.findById(equipmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Equipment not found."));

        if (!equipment.isOwnedBy(admin.getOrganization().getId())) {
            throw new ForbiddenOperationException("You can only manage equipment belonging to your own organization.");
        }

        return equipment;
    }
}
