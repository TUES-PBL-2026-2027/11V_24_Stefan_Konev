/**
 * ShareLab Organization Profile Controller (ORG_ADMIN only)
 * Loads and updates the acting administrator's organization profile with live preview feedback.
 */
(function () {
    "use strict";

    const ALLOWED_TYPES = new Set(["SCHOOL", "UNIVERSITY", "OTHER"]);
    const EMAIL_REGEX = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;

    const alertContainer = document.getElementById("page-alert");
    const blockedEl = document.getElementById("access-blocked");
    const pageContentEl = document.getElementById("page-content");
    const loadingEl = document.getElementById("org-loading");
    const layoutEl = document.getElementById("org-layout");

    const form = document.getElementById("org-form");
    const dirtyBadge = document.getElementById("org-dirty-badge");
    const nameInput = document.getElementById("org-name");
    const typeSelect = document.getElementById("org-type");
    const addressInput = document.getElementById("org-address");
    const emailInput = document.getElementById("org-email");
    const phoneInput = document.getElementById("org-phone");
    const saveBtn = document.getElementById("save-btn");
    const saveSpinner = document.getElementById("save-spinner");
    const saveText = document.getElementById("save-text");
    const resetBtn = document.getElementById("reset-btn");

    const previewNameEl = document.getElementById("preview-name");
    const previewTypeEl = document.getElementById("preview-type");
    const previewAddressEl = document.getElementById("preview-address");
    const previewEmailEl = document.getElementById("preview-email");
    const previewPhoneEl = document.getElementById("preview-phone");

    const summaryStatusEl = document.getElementById("summary-status");
    const summaryTypeEl = document.getElementById("summary-type");
    const summaryCreatedAtEl = document.getElementById("summary-created-at");

    const fieldInputs = {
        name: nameInput,
        type: typeSelect,
        address: addressInput,
        contactEmail: emailInput,
        phone: phoneInput
    };
    const fieldErrorEls = {
        name: document.getElementById("err-name"),
        type: document.getElementById("err-type"),
        address: document.getElementById("err-address"),
        contactEmail: document.getElementById("err-contactEmail"),
        phone: document.getElementById("err-phone")
    };

    let currentUser = null;
    let currentOrganization = null;

    function updateLivePreviewAndDirtyState() {
        const name = nameInput.value.trim();
        const type = typeSelect.value;
        const address = addressInput.value.trim();
        const email = emailInput.value.trim();
        const phone = phoneInput.value.trim();

        if (previewNameEl) {
            previewNameEl.textContent = name || "Organization Name";
        }
        if (previewTypeEl) {
            previewTypeEl.textContent = type ? ShareLabUI.formatOrgType(type) : "Institution Type";
        }
        if (previewAddressEl) {
            previewAddressEl.textContent = address || "Address not specified";
        }
        if (previewEmailEl) {
            previewEmailEl.textContent = email || "Contact email not specified";
        }
        if (previewPhoneEl) {
            previewPhoneEl.textContent = phone || "Phone not specified";
        }

        if (currentOrganization && dirtyBadge) {
            const isDirty = name !== (currentOrganization.name || "")
                || type !== (currentOrganization.type || "")
                || address !== (currentOrganization.address || "")
                || email !== (currentOrganization.contactEmail || "")
                || phone !== (currentOrganization.phone || "");
            dirtyBadge.classList.toggle("d-none", !isDirty);
        }
    }

    function populateOrganization(org) {
        currentOrganization = org;
        nameInput.value = org.name || "";
        typeSelect.value = org.type || "";
        addressInput.value = org.address || "";
        emailInput.value = org.contactEmail || "";
        phoneInput.value = org.phone || "";

        summaryStatusEl.innerHTML = ShareLabUI.renderStatusBadge(org.active ? "ACTIVE" : "INACTIVE");
        summaryTypeEl.textContent = ShareLabUI.formatOrgType(org.type);
        summaryCreatedAtEl.textContent = ShareLabUI.formatDateTime(org.createdAt);

        updateLivePreviewAndDirtyState();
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

    function setSaving(isSaving) {
        saveBtn.disabled = isSaving;
        resetBtn.disabled = isSaving;
        saveSpinner.classList.toggle("d-none", !isSaving);
        saveText.innerHTML = isSaving
            ? "Saving Changes..."
            : `<i class="bi bi-check-lg me-1"></i>Save Changes`;
    }

    function validateClientSide() {
        const name = nameInput.value.trim();
        const type = typeSelect.value.trim();
        const address = addressInput.value.trim();
        const contactEmail = emailInput.value.trim();
        const phone = phoneInput.value.trim();

        let valid = true;

        if (!name) {
            setFieldError("name", "Organization name must not be blank.");
            valid = false;
        } else if (name.length > 150) {
            setFieldError("name", "Organization name must not exceed 150 characters.");
            valid = false;
        }

        if (!type || !ALLOWED_TYPES.has(type)) {
            setFieldError("type", "Please select a valid organization type.");
            valid = false;
        }

        if (!address) {
            setFieldError("address", "Organization address must not be blank.");
            valid = false;
        } else if (address.length > 255) {
            setFieldError("address", "Organization address must not exceed 255 characters.");
            valid = false;
        }

        if (!contactEmail) {
            setFieldError("contactEmail", "Contact email must not be blank.");
            valid = false;
        } else if (!EMAIL_REGEX.test(contactEmail)) {
            setFieldError("contactEmail", "Contact email must be a valid email address.");
            valid = false;
        } else if (contactEmail.length > 150) {
            setFieldError("contactEmail", "Contact email must not exceed 150 characters.");
            valid = false;
        }

        if (phone.length > 30) {
            setFieldError("phone", "Phone number must not exceed 30 characters.");
            valid = false;
        }

        return valid;
    }

    async function handleSubmit(event) {
        event.preventDefault();
        clearValidation();
        ShareLabUI.clearAlert(alertContainer);

        if (!validateClientSide()) {
            ShareLabUI.showAlert(alertContainer, "Please correct the highlighted fields and try again.", "danger");
            return;
        }

        const phoneValue = phoneInput.value.trim();
        const payload = {
            name: nameInput.value.trim(),
            type: typeSelect.value,
            address: addressInput.value.trim(),
            contactEmail: emailInput.value.trim(),
            phone: phoneValue === "" ? null : phoneValue
        };

        setSaving(true);
        try {
            const updated = await ShareLabApi.updateMyOrganization(payload);
            populateOrganization(updated);

            if (currentUser) {
                currentUser = {
                    ...currentUser,
                    organizationName: updated.name,
                    organizationType: updated.type
                };
                ShareLabAuth.setCachedUser(currentUser);
                ShareLabAuth.renderNavbar(currentUser, "organization");
            }

            ShareLabUI.showAlert(
                alertContainer,
                "Organization profile updated successfully.",
                "success"
            );
        } catch (error) {
            if (error.fieldErrors && typeof error.fieldErrors === "object") {
                Object.entries(error.fieldErrors).forEach(([field, msg]) => {
                    setFieldError(field, msg);
                });
            }
            ShareLabUI.showAlert(
                alertContainer,
                error.message || "Unable to update organization profile.",
                "danger",
                error.fieldErrors
            );
        } finally {
            setSaving(false);
        }
    }

    async function init() {
        const authResult = await ShareLabAuth.requireAuth({
            activePage: "organization",
            requireOrgAdmin: true
        });
        if (!authResult) {
            return;
        }
        if (!authResult.authorized) {
            blockedEl.classList.remove("d-none");
            return;
        }

        currentUser = authResult.user;
        pageContentEl.classList.remove("d-none");

        Object.values(fieldInputs).forEach((el) => {
            el.addEventListener("input", updateLivePreviewAndDirtyState);
            el.addEventListener("change", updateLivePreviewAndDirtyState);
        });

        form.addEventListener("submit", handleSubmit);
        resetBtn.addEventListener("click", () => {
            if (currentOrganization) {
                clearValidation();
                ShareLabUI.clearAlert(alertContainer);
                populateOrganization(currentOrganization);
            }
        });

        try {
            const org = await ShareLabApi.getMyOrganization();
            populateOrganization(org);
            loadingEl.classList.add("d-none");
            layoutEl.classList.remove("d-none");
        } catch (error) {
            loadingEl.classList.add("d-none");
            ShareLabUI.showAlert(
                alertContainer,
                error.message || "Unable to load organization profile.",
                "danger"
            );
        }
    }

    document.addEventListener("DOMContentLoaded", init);
})();
