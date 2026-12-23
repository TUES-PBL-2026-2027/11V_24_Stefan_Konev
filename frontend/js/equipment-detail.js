/**
 * ShareLab Equipment Detail & Lifecycle Actions Controller
 */
(function () {
    "use strict";

    const alertContainer = document.getElementById("page-alert");
    const loadingEl = document.getElementById("detail-loading");
    const errorEl = document.getElementById("detail-error");
    const errorMessageEl = document.getElementById("detail-error-message");
    const contentEl = document.getElementById("detail-content");

    const breadcrumbName = document.getElementById("breadcrumb-name");
    const statusBadgeEl = document.getElementById("detail-status-badge");
    const conditionBadgeEl = document.getElementById("detail-condition-badge");
    const ownOrgBadgeEl = document.getElementById("detail-own-org-badge");
    const nameEl = document.getElementById("detail-name");
    const modelEl = document.getElementById("detail-model");
    const descriptionEl = document.getElementById("detail-description");

    const categoryEl = document.getElementById("detail-category");
    const metaModelEl = document.getElementById("detail-meta-model");
    const metaConditionEl = document.getElementById("detail-meta-condition");
    const metaStatusEl = document.getElementById("detail-meta-status");
    const orgNameEl = document.getElementById("detail-org-name");
    const orgTypeEl = document.getElementById("detail-org-type");
    const createdAtEl = document.getElementById("detail-created-at");

    const reservationContentEl = document.getElementById("reservation-content");
    const managementPanel = document.getElementById("management-panel");
    const editBtn = document.getElementById("edit-equipment-btn");
    const deactivateBtn = document.getElementById("deactivate-btn");
    const reactivateBtn = document.getElementById("reactivate-btn");

    let currentUser = null;
    let currentEquipment = null;

    function showErrorState(message) {
        loadingEl.classList.add("d-none");
        contentEl.classList.add("d-none");
        errorMessageEl.textContent = message;
        errorEl.classList.remove("d-none");
    }

    function renderReservationSection(equipment, user) {
        const isOwnOrg = equipment.organizationId === user.organizationId;

        if (isOwnOrg) {
            reservationContentEl.innerHTML = `
                <div class="alert alert-info d-flex align-items-start gap-2 mb-0" role="status">
                    <i class="bi bi-info-circle-fill mt-1 flex-shrink-0"></i>
                    <div>You cannot reserve equipment belonging to your own organization.</div>
                </div>
            `;
            return;
        }

        if (equipment.status === "INACTIVE") {
            reservationContentEl.innerHTML = `
                <div class="alert alert-warning d-flex align-items-start gap-2 mb-0" role="status">
                    <i class="bi bi-exclamation-triangle-fill mt-1 flex-shrink-0"></i>
                    <div>This equipment is currently inactive and cannot accept new reservation requests.</div>
                </div>
            `;
            return;
        }

        reservationContentEl.innerHTML = `
            <div class="border rounded-3 bg-light p-3 p-md-4">
                <div class="d-flex align-items-start gap-3">
                    <i class="bi bi-calendar-range fs-3 text-primary flex-shrink-0"></i>
                    <div>
                        <p class="fw-semibold mb-1">Available for Reservation Requests</p>
                        <p class="text-muted small mb-3">
                            This device is active and owned by a partner institution. The interactive date-range reservation request form will be activated in Milestone 9.
                        </p>
                        <div class="d-flex flex-wrap gap-2">
                            <a href="my-reservations.html" class="btn btn-sm btn-outline-primary">
                                <i class="bi bi-calendar-check me-1"></i>View My Reservations
                            </a>
                            <a href="equipment.html" class="btn btn-sm btn-outline-secondary">
                                Browse Other Equipment
                            </a>
                        </div>
                    </div>
                </div>
            </div>
        `;
    }

    function renderEquipment(equipment, user) {
        currentEquipment = equipment;
        const isOwnOrg = equipment.organizationId === user.organizationId;
        const canManage = ShareLabAuth.isOrgAdmin(user) && isOwnOrg;
        const modelDisplay = equipment.model && equipment.model.trim() !== ""
            ? equipment.model
            : "Not specified";

        document.title = `${equipment.name} — ShareLab`;
        breadcrumbName.textContent = equipment.name;
        nameEl.textContent = equipment.name;
        modelEl.textContent = equipment.model && equipment.model.trim() !== ""
            ? `Model: ${equipment.model}`
            : "Model not specified";
        descriptionEl.textContent = equipment.description;

        statusBadgeEl.innerHTML = ShareLabUI.renderStatusBadge(equipment.status);
        conditionBadgeEl.innerHTML = ShareLabUI.renderConditionBadge(equipment.condition);
        ownOrgBadgeEl.classList.toggle("d-none", !isOwnOrg);

        categoryEl.textContent = equipment.categoryName;
        metaModelEl.textContent = modelDisplay;
        metaConditionEl.innerHTML = ShareLabUI.renderConditionBadge(equipment.condition);
        metaStatusEl.innerHTML = ShareLabUI.renderStatusBadge(equipment.status);
        orgNameEl.textContent = equipment.organizationName;
        orgTypeEl.textContent = ShareLabUI.formatOrgType(equipment.organizationType);
        createdAtEl.textContent = ShareLabUI.formatDateTime(equipment.createdAt);

        renderReservationSection(equipment, user);

        if (canManage) {
            managementPanel.classList.remove("d-none");
            editBtn.href = `equipment-form.html?id=${encodeURIComponent(equipment.id)}`;
            const isActive = equipment.status === "ACTIVE";
            deactivateBtn.classList.toggle("d-none", !isActive);
            reactivateBtn.classList.toggle("d-none", isActive);
        } else {
            managementPanel.classList.add("d-none");
        }

        loadingEl.classList.add("d-none");
        errorEl.classList.add("d-none");
        contentEl.classList.remove("d-none");
    }

    async function handleStatusChange(action) {
        if (!currentEquipment) {
            return;
        }
        const isDeactivate = action === "deactivate";
        const confirmed = await ShareLabUI.confirmAction({
            title: isDeactivate ? "Deactivate Equipment" : "Reactivate Equipment",
            message: isDeactivate
                ? `Deactivate "${currentEquipment.name}"? It will be hidden from the active catalog and cannot receive new reservation requests or approvals while inactive. Existing reservations will be preserved.`
                : `Reactivate "${currentEquipment.name}"? It will become visible in the active catalog and eligible for reservations again.`,
            confirmText: isDeactivate ? "Deactivate" : "Reactivate",
            confirmVariant: isDeactivate ? "danger" : "success"
        });

        if (!confirmed) {
            return;
        }

        deactivateBtn.disabled = true;
        reactivateBtn.disabled = true;
        ShareLabUI.clearAlert(alertContainer);

        try {
            const updated = isDeactivate
                ? await ShareLabApi.deactivateEquipment(currentEquipment.id)
                : await ShareLabApi.reactivateEquipment(currentEquipment.id);
            renderEquipment(updated, currentUser);
            ShareLabUI.showAlert(
                alertContainer,
                isDeactivate
                    ? "Equipment has been deactivated and removed from active listings."
                    : "Equipment has been reactivated and is now visible in the active catalog.",
                "success"
            );
        } catch (error) {
            ShareLabUI.showAlert(
                alertContainer,
                error.message || "Failed to update equipment status.",
                "danger"
            );
        } finally {
            deactivateBtn.disabled = false;
            reactivateBtn.disabled = false;
        }
    }

    async function init() {
        const authResult = await ShareLabAuth.requireAuth({ activePage: "equipment" });
        if (!authResult) {
            return;
        }
        currentUser = authResult.user;
        ShareLabUI.consumeFlashMessage(alertContainer);

        const params = new URLSearchParams(window.location.search);
        const rawId = params.get("id");
        const equipmentId = rawId ? rawId.trim() : "";

        if (!equipmentId || !/^\d+$/.test(equipmentId)) {
            showErrorState("Invalid or missing equipment ID in the URL.");
            return;
        }

        deactivateBtn.addEventListener("click", () => handleStatusChange("deactivate"));
        reactivateBtn.addEventListener("click", () => handleStatusChange("reactivate"));

        try {
            const equipment = await ShareLabApi.getEquipmentById(equipmentId);
            renderEquipment(equipment, currentUser);
        } catch (error) {
            if (error.status === 404) {
                showErrorState("This equipment record does not exist or belongs to an inactive organization.");
            } else {
                showErrorState(error.message || "Unable to load equipment details.");
            }
        }
    }

    document.addEventListener("DOMContentLoaded", init);
})();
