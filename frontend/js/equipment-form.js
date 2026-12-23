/**
 * ShareLab Equipment Create & Edit Form Controller
 * Create mode (no ?id): accessible to MEMBER and ORG_ADMIN.
 * Edit mode (?id=N): restricted to ORG_ADMIN of the owning organization.
 */
(function () {
    "use strict";

    const ALLOWED_CONDITIONS = new Set(["NEW", "VERY_GOOD", "GOOD", "FAIR"]);

    const alertContainer = document.getElementById("page-alert");
    const breadcrumbAction = document.getElementById("breadcrumb-action");
    const pageTitleEl = document.getElementById("form-page-title");
    const pageSubtitleEl = document.getElementById("form-page-subtitle");
    const backLink = document.getElementById("back-link");
    const cancelBtn = document.getElementById("cancel-btn");

    const loadingEl = document.getElementById("form-loading");
    const blockedEl = document.getElementById("form-blocked");
    const blockedTitleEl = document.getElementById("form-blocked-title");
    const blockedMessageEl = document.getElementById("form-blocked-message");
    const contentEl = document.getElementById("form-content");

    const form = document.getElementById("equipment-form");
    const nameInput = document.getElementById("eq-name");
    const categorySelect = document.getElementById("eq-category");
    const conditionSelect = document.getElementById("eq-condition");
    const modelInput = document.getElementById("eq-model");
    const descriptionInput = document.getElementById("eq-description");
    const descriptionCount = document.getElementById("description-count");

    const submitBtn = document.getElementById("submit-btn");
    const submitSpinner = document.getElementById("submit-spinner");
    const submitText = document.getElementById("submit-text");

    const createInfoCard = document.getElementById("create-info-card");
    const ownerOrgLabel = document.getElementById("owner-org-label");
    const lifecycleCard = document.getElementById("lifecycle-card");
    const lifecycleStatusBadge = document.getElementById("lifecycle-status-badge");
    const deactivateBtn = document.getElementById("form-deactivate-btn");
    const reactivateBtn = document.getElementById("form-reactivate-btn");

    const fieldInputs = {
        name: nameInput,
        categoryId: categorySelect,
        condition: conditionSelect,
        model: modelInput,
        description: descriptionInput
    };

    const fieldErrorEls = {
        name: document.getElementById("err-name"),
        categoryId: document.getElementById("err-categoryId"),
        condition: document.getElementById("err-condition"),
        model: document.getElementById("err-model"),
        description: document.getElementById("err-description")
    };

    let isEditMode = false;
    let editEquipmentId = null;
    let currentEquipment = null;

    function showBlocked(title, message) {
        loadingEl.classList.add("d-none");
        contentEl.classList.add("d-none");
        blockedTitleEl.textContent = title;
        blockedMessageEl.textContent = message;
        blockedEl.classList.remove("d-none");
    }

    function updateDescriptionCounter() {
        descriptionCount.textContent = `${descriptionInput.value.length} / 5000`;
    }

    function clearValidation() {
        Object.keys(fieldInputs).forEach((key) => {
            fieldInputs[key].classList.remove("is-invalid");
            fieldErrorEls[key].textContent = "";
        });
    }

    function setFieldError(field, message) {
        if (fieldInputs[field] && fieldErrorEls[field]) {
            fieldInputs[field].classList.add("is-invalid");
            fieldErrorEls[field].textContent = message;
        }
    }

    function applyServerFieldErrors(fieldErrors) {
        if (!fieldErrors || typeof fieldErrors !== "object") {
            return;
        }
        Object.entries(fieldErrors).forEach(([field, msg]) => {
            setFieldError(field, msg);
        });
    }

    function setSubmitting(isSubmitting) {
        submitBtn.disabled = isSubmitting;
        submitSpinner.classList.toggle("d-none", !isSubmitting);
        if (isSubmitting) {
            submitText.textContent = isEditMode ? "Saving Changes..." : "Publishing...";
        } else {
            submitText.textContent = isEditMode ? "Save Changes" : "Publish Equipment";
        }
    }

    function populateCategories(categories) {
        const options = categories.map(
            (cat) => `<option value="${ShareLabUI.escapeHtml(cat.id)}">${ShareLabUI.escapeHtml(cat.name)}</option>`
        );
        categorySelect.innerHTML = `<option value="">Select a category...</option>${options.join("")}`;
    }

    function renderLifecyclePanel(equipment) {
        currentEquipment = equipment;
        lifecycleStatusBadge.innerHTML = ShareLabUI.renderStatusBadge(equipment.status);
        const isActive = equipment.status === "ACTIVE";
        deactivateBtn.classList.toggle("d-none", !isActive);
        reactivateBtn.classList.toggle("d-none", isActive);
    }

    function validateClientSide() {
        const name = nameInput.value.trim();
        const categoryId = categorySelect.value.trim();
        const condition = conditionSelect.value.trim();
        const model = modelInput.value.trim();
        const description = descriptionInput.value.trim();

        let valid = true;

        if (!name) {
            setFieldError("name", "Equipment name must not be blank.");
            valid = false;
        } else if (name.length > 150) {
            setFieldError("name", "Equipment name must not exceed 150 characters.");
            valid = false;
        }

        if (!categoryId || !/^\d+$/.test(categoryId)) {
            setFieldError("categoryId", "Please select a valid category.");
            valid = false;
        }

        if (!condition || !ALLOWED_CONDITIONS.has(condition)) {
            setFieldError("condition", "Please select a valid equipment condition.");
            valid = false;
        }

        if (model.length > 100) {
            setFieldError("model", "Equipment model must not exceed 100 characters.");
            valid = false;
        }

        if (!description) {
            setFieldError("description", "Equipment description must not be blank.");
            valid = false;
        } else if (description.length > 5000) {
            setFieldError("description", "Equipment description must not exceed 5000 characters.");
            valid = false;
        }

        return valid;
    }

    async function handleStatusChange(action) {
        if (!currentEquipment) {
            return;
        }
        const isDeactivate = action === "deactivate";
        const confirmed = await ShareLabUI.confirmAction({
            title: isDeactivate ? "Deactivate Equipment" : "Reactivate Equipment",
            message: isDeactivate
                ? `Deactivate "${currentEquipment.name}"? It will be hidden from active search and cannot receive new reservation requests or approvals while inactive.`
                : `Reactivate "${currentEquipment.name}"? It will reappear in active search results and become available for reservations.`,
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
            renderLifecyclePanel(updated);
            ShareLabUI.showAlert(
                alertContainer,
                isDeactivate
                    ? "Equipment has been deactivated."
                    : "Equipment has been reactivated.",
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

    async function handleSubmit(event) {
        event.preventDefault();
        clearValidation();
        ShareLabUI.clearAlert(alertContainer);

        if (!validateClientSide()) {
            ShareLabUI.showAlert(alertContainer, "Please correct the highlighted fields and try again.", "danger");
            return;
        }

        const modelValue = modelInput.value.trim();
        const payload = {
            name: nameInput.value.trim(),
            description: descriptionInput.value.trim(),
            model: modelValue === "" ? null : modelValue,
            condition: conditionSelect.value,
            categoryId: Number(categorySelect.value)
        };

        setSubmitting(true);
        try {
            if (isEditMode) {
                const updated = await ShareLabApi.updateEquipment(editEquipmentId, payload);
                ShareLabUI.setFlashMessage(`"${updated.name}" has been updated successfully.`, "success");
                window.location.href = `equipment-detail.html?id=${encodeURIComponent(updated.id)}`;
            } else {
                const created = await ShareLabApi.createEquipment(payload);
                ShareLabUI.setFlashMessage(`"${created.name}" has been published to the ShareLab catalog.`, "success");
                window.location.href = `equipment-detail.html?id=${encodeURIComponent(created.id)}`;
            }
        } catch (error) {
            applyServerFieldErrors(error.fieldErrors);
            ShareLabUI.showAlert(
                alertContainer,
                error.message || "Unable to save equipment. Please review your input and try again.",
                "danger",
                error.fieldErrors
            );
            setSubmitting(false);
        }
    }

    async function init() {
        const params = new URLSearchParams(window.location.search);
        const rawId = params.get("id");
        if (rawId !== null && rawId.trim() !== "") {
            isEditMode = true;
            editEquipmentId = rawId.trim();
        }

        const authResult = await ShareLabAuth.requireAuth({
            activePage: isEditMode ? "equipment" : "equipment-form"
        });
        if (!authResult) {
            return;
        }
        const { user } = authResult;

        if (isEditMode) {
            document.title = "Edit Equipment — ShareLab";
            breadcrumbAction.textContent = "Edit";
            pageTitleEl.textContent = "Edit Equipment";
            pageSubtitleEl.textContent = "Update specifications or manage lifecycle status for your organization's device.";
            submitText.textContent = "Save Changes";

            if (!/^\d+$/.test(editEquipmentId)) {
                showBlocked("Invalid Equipment ID", "The equipment ID in the URL is not valid.");
                return;
            }

            if (!ShareLabAuth.isOrgAdmin(user)) {
                showBlocked(
                    "403 — Forbidden",
                    "Only an organization administrator (ORG_ADMIN) can edit equipment."
                );
                return;
            }

            const detailUrl = `equipment-detail.html?id=${encodeURIComponent(editEquipmentId)}`;
            backLink.href = detailUrl;
            cancelBtn.href = detailUrl;
        } else {
            ownerOrgLabel.textContent = user.organizationName;
        }

        try {
            const categories = await ShareLabApi.getCategories();
            populateCategories(categories || []);

            if (isEditMode) {
                const equipment = await ShareLabApi.getEquipmentById(editEquipmentId);

                if (equipment.organizationId !== user.organizationId) {
                    showBlocked(
                        "403 — Forbidden",
                        "You can only edit equipment belonging to your own organization."
                    );
                    return;
                }

                nameInput.value = equipment.name || "";
                categorySelect.value = equipment.categoryId != null ? String(equipment.categoryId) : "";
                conditionSelect.value = equipment.condition || "";
                modelInput.value = equipment.model || "";
                descriptionInput.value = equipment.description || "";
                updateDescriptionCounter();

                createInfoCard.classList.add("d-none");
                lifecycleCard.classList.remove("d-none");
                renderLifecyclePanel(equipment);
            }

            descriptionInput.addEventListener("input", updateDescriptionCounter);
            form.addEventListener("submit", handleSubmit);
            deactivateBtn.addEventListener("click", () => handleStatusChange("deactivate"));
            reactivateBtn.addEventListener("click", () => handleStatusChange("reactivate"));

            loadingEl.classList.add("d-none");
            contentEl.classList.remove("d-none");
        } catch (error) {
            if (isEditMode && error.status === 404) {
                showBlocked(
                    "404 — Equipment Not Found",
                    "The requested equipment could not be found or belongs to an inactive organization."
                );
            } else {
                showBlocked(
                    "Unable to Load Form",
                    error.message || "Failed to load required data from the server."
                );
            }
        }
    }

    document.addEventListener("DOMContentLoaded", init);
})();
