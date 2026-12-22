package com.sharelab.application;

import com.sharelab.TestFixtures;
import com.sharelab.domain.exception.ForbiddenOperationException;
import com.sharelab.domain.exception.ResourceNotFoundException;
import com.sharelab.domain.model.Category;
import com.sharelab.domain.model.Equipment;
import com.sharelab.domain.model.EquipmentCondition;
import com.sharelab.domain.model.EquipmentSearchCriteria;
import com.sharelab.domain.model.EquipmentStatus;
import com.sharelab.domain.model.Organization;
import com.sharelab.domain.model.OrganizationType;
import com.sharelab.domain.model.User;
import com.sharelab.domain.model.UserRole;
import com.sharelab.domain.repository.CategoryRepository;
import com.sharelab.domain.repository.EquipmentRepository;
import com.sharelab.domain.repository.UserRepository;
import com.sharelab.infrastructure.persistence.EquipmentSpecifications;
import com.sharelab.presentation.dto.request.CreateEquipmentRequest;
import com.sharelab.presentation.dto.request.UpdateEquipmentRequest;
import com.sharelab.presentation.dto.response.EquipmentResponse;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EquipmentServiceTest {

    @Mock
    private EquipmentRepository equipmentRepository;

    @Mock
    private CategoryRepository categoryRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private EquipmentService equipmentService;

    private Organization orgA;
    private Organization orgB;
    private User adminA;
    private User memberA;
    private User adminB;
    private Category laptops;
    private Category cameras;
    private Equipment equipmentA;

    @BeforeEach
    void setUp() {
        orgA = TestFixtures.organization(1L, "Org A University", OrganizationType.UNIVERSITY, true);
        orgB = TestFixtures.organization(2L, "Org B School", OrganizationType.SCHOOL, true);
        adminA = TestFixtures.user(10L, "Admin A", "admin@orga.edu", UserRole.ORG_ADMIN, orgA, true);
        memberA = TestFixtures.user(11L, "Member A", "member@orga.edu", UserRole.MEMBER, orgA, true);
        adminB = TestFixtures.user(20L, "Admin B", "admin@orgb.edu", UserRole.ORG_ADMIN, orgB, true);
        laptops = TestFixtures.category(1L, "Laptops");
        cameras = TestFixtures.category(3L, "Cameras");
        equipmentA = TestFixtures.equipment(100L, "Dell Latitude", laptops, orgA, EquipmentStatus.ACTIVE);
    }

    @Nested
    @DisplayName("createEquipment")
    class CreateEquipmentTests {

        @Test
        @DisplayName("allows MEMBER to publish equipment assigned to own org starting as ACTIVE")
        void allowsMemberToCreateEquipment() {
            CreateEquipmentRequest request = new CreateEquipmentRequest(
                    "Sony A7 IV", "Full-frame camera", "ILCE-7M4", EquipmentCondition.NEW, cameras.getId()
            );

            when(userRepository.findByIdWithOrganization(memberA.getId())).thenReturn(Optional.of(memberA));
            when(categoryRepository.findById(cameras.getId())).thenReturn(Optional.of(cameras));
            when(equipmentRepository.save(any(Equipment.class))).thenAnswer(inv -> {
                Equipment eq = inv.getArgument(0);
                ReflectionTestUtils.setField(eq, "id", 200L);
                ReflectionTestUtils.setField(eq, "createdAt", TestFixtures.DEFAULT_TIMESTAMP);
                return eq;
            });

            EquipmentResponse response = equipmentService.createEquipment(memberA.getId(), request);

            assertThat(response.id()).isEqualTo(200L);
            assertThat(response.name()).isEqualTo("Sony A7 IV");
            assertThat(response.status()).isEqualTo(EquipmentStatus.ACTIVE);
            assertThat(response.organizationId()).isEqualTo(orgA.getId());
            assertThat(response.categoryId()).isEqualTo(cameras.getId());
        }

        @Test
        @DisplayName("allows ORG_ADMIN to publish equipment assigned to own org starting as ACTIVE")
        void allowsOrgAdminToCreateEquipment() {
            CreateEquipmentRequest request = new CreateEquipmentRequest(
                    "MacBook Pro", "M3 Pro laptop", "A2992", EquipmentCondition.GOOD, laptops.getId()
            );

            when(userRepository.findByIdWithOrganization(adminA.getId())).thenReturn(Optional.of(adminA));
            when(categoryRepository.findById(laptops.getId())).thenReturn(Optional.of(laptops));
            when(equipmentRepository.save(any(Equipment.class))).thenAnswer(inv -> {
                Equipment eq = inv.getArgument(0);
                ReflectionTestUtils.setField(eq, "id", 201L);
                ReflectionTestUtils.setField(eq, "createdAt", TestFixtures.DEFAULT_TIMESTAMP);
                return eq;
            });

            EquipmentResponse response = equipmentService.createEquipment(adminA.getId(), request);

            assertThat(response.id()).isEqualTo(201L);
            assertThat(response.status()).isEqualTo(EquipmentStatus.ACTIVE);
            assertThat(response.organizationId()).isEqualTo(orgA.getId());
        }

        @Test
        @DisplayName("throws ResourceNotFoundException when category does not exist")
        void rejectsMissingCategory() {
            CreateEquipmentRequest request = new CreateEquipmentRequest(
                    "Item", "Desc", null, EquipmentCondition.FAIR, 999L
            );
            when(userRepository.findByIdWithOrganization(memberA.getId())).thenReturn(Optional.of(memberA));
            when(categoryRepository.findById(999L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> equipmentService.createEquipment(memberA.getId(), request))
                    .isInstanceOf(ResourceNotFoundException.class);

            verify(equipmentRepository, never()).save(any());
        }

        @Test
        @DisplayName("rejects creation by inactive user or user of inactive organization")
        void rejectsInactiveUserOrOrg() {
            CreateEquipmentRequest request = new CreateEquipmentRequest(
                    "Item", "Desc", null, EquipmentCondition.GOOD, laptops.getId()
            );
            User inactiveUser = TestFixtures.user(12L, "Inactive", "in@orga.edu", UserRole.MEMBER, orgA, false);
            Organization inactiveOrg = TestFixtures.organization(3L, "Closed", OrganizationType.OTHER, false);
            User userInInactiveOrg = TestFixtures.user(13L, "User", "u@closed.edu", UserRole.MEMBER, inactiveOrg, true);

            when(userRepository.findByIdWithOrganization(inactiveUser.getId())).thenReturn(Optional.of(inactiveUser));
            when(userRepository.findByIdWithOrganization(userInInactiveOrg.getId())).thenReturn(Optional.of(userInInactiveOrg));

            assertThatThrownBy(() -> equipmentService.createEquipment(inactiveUser.getId(), request))
                    .isInstanceOf(ForbiddenOperationException.class);
            assertThatThrownBy(() -> equipmentService.createEquipment(userInInactiveOrg.getId(), request))
                    .isInstanceOf(ForbiddenOperationException.class);

            verify(equipmentRepository, never()).save(any());
        }
    }

    @Nested
    @DisplayName("update, deactivate, reactivate")
    class LifecycleTests {

        @Test
        @DisplayName("allows ORG_ADMIN to edit own organization's equipment")
        void allowsAdminToEditOwnEquipment() {
            UpdateEquipmentRequest request = new UpdateEquipmentRequest(
                    "Updated Laptop", "Updated desc", "Model-Z", EquipmentCondition.FAIR, cameras.getId()
            );
            when(userRepository.findByIdWithOrganization(adminA.getId())).thenReturn(Optional.of(adminA));
            when(equipmentRepository.findById(equipmentA.getId())).thenReturn(Optional.of(equipmentA));
            when(categoryRepository.findById(cameras.getId())).thenReturn(Optional.of(cameras));
            when(equipmentRepository.save(equipmentA)).thenReturn(equipmentA);

            EquipmentResponse response = equipmentService.updateEquipment(adminA.getId(), equipmentA.getId(), request);

            assertThat(response.name()).isEqualTo("Updated Laptop");
            assertThat(response.description()).isEqualTo("Updated desc");
            assertThat(response.model()).isEqualTo("Model-Z");
            assertThat(response.condition()).isEqualTo(EquipmentCondition.FAIR);
            assertThat(response.categoryId()).isEqualTo(cameras.getId());
            verify(equipmentRepository).save(equipmentA);
        }

        @Test
        @DisplayName("rejects editing by MEMBER")
        void rejectsEditByMember() {
            UpdateEquipmentRequest request = new UpdateEquipmentRequest(
                    "Hacked", "Desc", null, EquipmentCondition.NEW, laptops.getId()
            );
            when(userRepository.findByIdWithOrganization(memberA.getId())).thenReturn(Optional.of(memberA));

            assertThatThrownBy(() -> equipmentService.updateEquipment(memberA.getId(), equipmentA.getId(), request))
                    .isInstanceOf(ForbiddenOperationException.class);

            verify(equipmentRepository, never()).save(any());
        }

        @Test
        @DisplayName("rejects editing by ORG_ADMIN from another organization")
        void rejectsCrossOrgEdit() {
            UpdateEquipmentRequest request = new UpdateEquipmentRequest(
                    "Hijack", "Desc", null, EquipmentCondition.NEW, laptops.getId()
            );
            when(userRepository.findByIdWithOrganization(adminB.getId())).thenReturn(Optional.of(adminB));
            when(equipmentRepository.findById(equipmentA.getId())).thenReturn(Optional.of(equipmentA));

            assertThatThrownBy(() -> equipmentService.updateEquipment(adminB.getId(), equipmentA.getId(), request))
                    .isInstanceOf(ForbiddenOperationException.class);

            verify(equipmentRepository, never()).save(any());
        }

        @Test
        @DisplayName("allows ORG_ADMIN to deactivate and reactivate own organization's equipment")
        void allowsAdminDeactivateAndReactivate() {
            when(userRepository.findByIdWithOrganization(adminA.getId())).thenReturn(Optional.of(adminA));
            when(equipmentRepository.findById(equipmentA.getId())).thenReturn(Optional.of(equipmentA));
            when(equipmentRepository.save(equipmentA)).thenReturn(equipmentA);

            EquipmentResponse deactivated = equipmentService.deactivateEquipment(adminA.getId(), equipmentA.getId());
            assertThat(deactivated.status()).isEqualTo(EquipmentStatus.INACTIVE);

            EquipmentResponse reactivated = equipmentService.reactivateEquipment(adminA.getId(), equipmentA.getId());
            assertThat(reactivated.status()).isEqualTo(EquipmentStatus.ACTIVE);
        }

        @Test
        @DisplayName("rejects deactivation and reactivation by MEMBER or cross-org ORG_ADMIN")
        void rejectsDeactivateAndReactivateUnauthorized() {
            when(userRepository.findByIdWithOrganization(memberA.getId())).thenReturn(Optional.of(memberA));
            when(userRepository.findByIdWithOrganization(adminB.getId())).thenReturn(Optional.of(adminB));
            when(equipmentRepository.findById(equipmentA.getId())).thenReturn(Optional.of(equipmentA));

            assertThatThrownBy(() -> equipmentService.deactivateEquipment(memberA.getId(), equipmentA.getId()))
                    .isInstanceOf(ForbiddenOperationException.class);
            assertThatThrownBy(() -> equipmentService.reactivateEquipment(memberA.getId(), equipmentA.getId()))
                    .isInstanceOf(ForbiddenOperationException.class);
            assertThatThrownBy(() -> equipmentService.deactivateEquipment(adminB.getId(), equipmentA.getId()))
                    .isInstanceOf(ForbiddenOperationException.class);
            assertThatThrownBy(() -> equipmentService.reactivateEquipment(adminB.getId(), equipmentA.getId()))
                    .isInstanceOf(ForbiddenOperationException.class);

            verify(equipmentRepository, never()).save(any());
        }
    }

    @Nested
    @DisplayName("queries and search")
    class QueryAndSearchTests {

        @Test
        @DisplayName("listOwnOrganizationEquipment returns ACTIVE and INACTIVE equipment for ORG_ADMIN only")
        void listsOwnOrgEquipment() {
            Equipment inactive = TestFixtures.equipment(101L, "Old Monitor", laptops, orgA, EquipmentStatus.INACTIVE);
            when(userRepository.findByIdWithOrganization(adminA.getId())).thenReturn(Optional.of(adminA));
            when(userRepository.findByIdWithOrganization(memberA.getId())).thenReturn(Optional.of(memberA));
            when(equipmentRepository.findByOrganizationId(orgA.getId())).thenReturn(List.of(equipmentA, inactive));

            List<EquipmentResponse> result = equipmentService.listOwnOrganizationEquipment(adminA.getId());

            assertThat(result).extracting(EquipmentResponse::status)
                    .containsExactly(EquipmentStatus.ACTIVE, EquipmentStatus.INACTIVE);
            assertThatThrownBy(() -> equipmentService.listOwnOrganizationEquipment(memberA.getId()))
                    .isInstanceOf(ForbiddenOperationException.class);
        }

        @Test
        @DisplayName("getEquipmentById hides equipment belonging to an inactive organization")
        void hidesEquipmentOfInactiveOrg() {
            Organization inactiveOrg = TestFixtures.organization(4L, "Closed", OrganizationType.SCHOOL, false);
            Equipment hidden = TestFixtures.equipment(102L, "Hidden", laptops, inactiveOrg, EquipmentStatus.ACTIVE);

            when(userRepository.findByIdWithOrganization(memberA.getId())).thenReturn(Optional.of(memberA));
            when(equipmentRepository.findById(equipmentA.getId())).thenReturn(Optional.of(equipmentA));
            when(equipmentRepository.findById(hidden.getId())).thenReturn(Optional.of(hidden));

            EquipmentResponse visible = equipmentService.getEquipmentById(memberA.getId(), equipmentA.getId());
            assertThat(visible.id()).isEqualTo(equipmentA.getId());

            assertThatThrownBy(() -> equipmentService.getEquipmentById(memberA.getId(), hidden.getId()))
                    .isInstanceOf(ResourceNotFoundException.class);
        }

        @Test
        @DisplayName("searchActiveEquipment delegates exact criteria combinations to repository")
        void delegatesSearchCriteria() {
            List<EquipmentSearchCriteria> cases = List.of(
                    new EquipmentSearchCriteria(null, null, null),
                    new EquipmentSearchCriteria("Laptop", null, null),
                    new EquipmentSearchCriteria(null, 1L, null),
                    new EquipmentSearchCriteria(null, null, 2L),
                    new EquipmentSearchCriteria("ThinkPad", 1L, 1L)
            );
            when(equipmentRepository.findActiveByCriteria(any(EquipmentSearchCriteria.class)))
                    .thenReturn(List.of(equipmentA));

            for (EquipmentSearchCriteria criteria : cases) {
                List<EquipmentResponse> results = equipmentService.searchActiveEquipment(criteria);
                assertThat(results).hasSize(1);
                assertThat(results.getFirst().id()).isEqualTo(equipmentA.getId());
            }

            ArgumentCaptor<EquipmentSearchCriteria> captor = ArgumentCaptor.forClass(EquipmentSearchCriteria.class);
            verify(equipmentRepository, org.mockito.Mockito.times(cases.size())).findActiveByCriteria(captor.capture());
            assertThat(captor.getAllValues()).containsExactlyElementsOf(cases);
        }
    }

    @Nested
    @DisplayName("EquipmentSpecifications")
    class SpecificationTests {

        @Test
        @DisplayName("returns null for blank name and null IDs")
        void returnsNullForEmptyFilters() {
            assertThat(EquipmentSpecifications.nameContains(null)).isNull();
            assertThat(EquipmentSpecifications.nameContains("   ")).isNull();
            assertThat(EquipmentSpecifications.hasCategory(null)).isNull();
            assertThat(EquipmentSpecifications.hasOrganization(null)).isNull();
        }

        @Test
        @DisplayName("escapes LIKE wildcards and backslash in nameContains")
        @SuppressWarnings("unchecked")
        void escapesLikeWildcards() {
            Root<Equipment> root = mock(Root.class);
            CriteriaQuery<?> query = mock(CriteriaQuery.class);
            CriteriaBuilder cb = mock(CriteriaBuilder.class);
            Path<Object> namePath = mock(Path.class);
            Expression<String> lowered = mock(Expression.class);
            Predicate likePredicate = mock(Predicate.class);

            when(root.get("name")).thenReturn(namePath);
            when(cb.lower(any(Expression.class))).thenReturn(lowered);
            when(cb.like(eq(lowered), eq("%100\\%\\_lab\\\\pc%"), eq('\\'))).thenReturn(likePredicate);

            Specification<Equipment> spec = EquipmentSpecifications.nameContains("  100%_Lab\\PC  ");
            Predicate result = spec.toPredicate(root, query, cb);

            assertThat(result).isSameAs(likePredicate);
            verify(cb).like(lowered, "%100\\%\\_lab\\\\pc%", '\\');
        }

        @Test
        @DisplayName("fromCriteria always applies active status and active organization predicates")
        @SuppressWarnings("unchecked")
        void fromCriteriaAlwaysAppliesActivePredicates() {
            Root<Equipment> root = mock(Root.class);
            CriteriaQuery<?> query = mock(CriteriaQuery.class);
            CriteriaBuilder cb = mock(CriteriaBuilder.class);

            Path<Object> statusPath = mock(Path.class);
            Path<Object> orgPath = mock(Path.class);
            Path<Object> orgActivePath = mock(Path.class);
            Path<Object> orgIdPath = mock(Path.class);
            Path<Object> catPath = mock(Path.class);
            Path<Object> catIdPath = mock(Path.class);
            Path<Object> namePath = mock(Path.class);
            Expression<String> lowered = mock(Expression.class);

            Predicate activePred = mock(Predicate.class);
            Predicate activeOrgPred = mock(Predicate.class);
            Predicate namePred = mock(Predicate.class);
            Predicate catPred = mock(Predicate.class);
            Predicate orgPred = mock(Predicate.class);
            Predicate combined = mock(Predicate.class);

            when(root.get("status")).thenReturn(statusPath);
            when(root.get("organization")).thenReturn(orgPath);
            when(orgPath.get("active")).thenReturn(orgActivePath);
            when(orgPath.get("id")).thenReturn(orgIdPath);
            when(root.get("category")).thenReturn(catPath);
            when(catPath.get("id")).thenReturn(catIdPath);
            when(root.get("name")).thenReturn(namePath);
            when(cb.lower(any(Expression.class))).thenReturn(lowered);

            when(cb.equal(statusPath, EquipmentStatus.ACTIVE)).thenReturn(activePred);
            when(cb.isTrue(any())).thenReturn(activeOrgPred);
            when(cb.like(eq(lowered), eq("%laptop%"), eq('\\'))).thenReturn(namePred);
            when(cb.equal(catIdPath, 1L)).thenReturn(catPred);
            when(cb.equal(orgIdPath, 2L)).thenReturn(orgPred);
            when(cb.and(any(Predicate.class), any(Predicate.class))).thenReturn(combined);

            EquipmentSearchCriteria criteria = new EquipmentSearchCriteria("Laptop", 1L, 2L);
            Specification<Equipment> spec = EquipmentSpecifications.fromCriteria(criteria);
            Predicate predicate = spec.toPredicate(root, query, cb);

            assertThat(predicate).isNotNull();
            verify(cb).equal(statusPath, EquipmentStatus.ACTIVE);
            verify(cb).isTrue(any());
            verify(cb).like(lowered, "%laptop%", '\\');
            verify(cb).equal(catIdPath, 1L);
            verify(cb).equal(orgIdPath, 2L);
        }
    }
}
