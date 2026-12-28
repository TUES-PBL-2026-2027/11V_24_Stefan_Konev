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
    const categoryIconEl = document.getElementById("detail-category-icon");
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
    const myDeviceReservationsEl = document.getElementById("my-device-reservations");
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

    async function loadMyExistingDeviceRequests(equipmentId) {
        if (!myDeviceReservationsEl) {
            return;
        }
        try {
            const allMine = await ShareLabApi.getMyReservations() || [];
            const matching = allMine.filter((r) => String(r.equipmentId) === String(equipmentId));
            if (matching.length === 0) {
                myDeviceReservationsEl.classList.add("d-none");
                myDeviceReservationsEl.innerHTML = "";
                return;
            }

            const items = matching.slice(0, 5).map((res) => `
                <div class="d-flex flex-wrap align-items-center justify-content-between gap-2 py-2 border-bottom">
                    <div class="small">
                        <i class="bi bi-calendar-event text-muted me-1"></i>
                        <span class="fw-semibold">${ShareLabUI.formatDate(res.startDate)} – ${ShareLabUI.formatDate(res.endDate)}</span>
                    </div>
                    <div class="d-flex align-items-center gap-1">
                        ${ShareLabUI.renderStatusBadge(res.status)}
                        ${res.status === "APPROVED" ? ShareLabUI.renderApprovedPhaseBadge(res.startDate, res.endDate) : ""}
                    </div>
                </div>
            `).join("");

            myDeviceReservationsEl.innerHTML = `
                <div class="sl-card-subtle p-3">
                    <div class="d-flex align-items-center justify-content-between mb-2">
                        <span class="small fw-bold text-uppercase text-muted">
                            <i class="bi bi-clock-history me-1"></i>Your Requests on This Device (${matching.length})
                        </span>
                        <a href="my-reservations.html" class="small text-decoration-none">View all</a>
                    </div>
                    ${items}
                </div>
            `;
            myDeviceReservationsEl.classList.remove("d-none");
        } catch {
            // Non-blocking supplementary info
        }
    }

    function renderReservationSection(equipment, user) {
        const isOwnOrg = equipment.organizationId === user.organizationId;

        if (isOwnOrg) {
            if (myDeviceReservationsEl) {
                myDeviceReservationsEl.classList.add("d-none");
            }
            reservationContentEl.innerHTML = `
                <div class="alert alert-info d-flex align-items-start gap-2 mb-0 rounded-3" role="status">
                    <i class="bi bi-info-circle-fill mt-1 flex-shrink-0"></i>
                    <div>You cannot reserve equipment belonging to your own organization.</div>
                </div>
            `;
            return;
        }

        loadMyExistingDeviceRequests(equipment.id);

        if (equipment.status === "INACTIVE") {
            reservationContentEl.innerHTML = `
                <div class="alert alert-warning d-flex align-items-start gap-2 mb-0 rounded-3" role="status">
                    <i class="bi bi-exclamation-triangle-fill mt-1 flex-shrink-0"></i>
                    <div>This equipment is currently inactive and cannot accept new reservation requests.</div>
                </div>
            `;
            return;
        }

        const todayIso = ShareLabUI.getTodayIsoDate();
        reservationContentEl.innerHTML = `
            <div id="reservation-alert" aria-live="polite"></div>
            <p class="text-muted small mb-3">
                Submit a temporary reservation request for this device. Dates are <strong>inclusive</strong> of both start and end dates, and requests remain <strong>PENDING</strong> until approved or rejected by the owning institution's administrator.
            </p>

            <div class="d-flex flex-wrap align-items-center gap-2 mb-3">
                <span class="small text-muted fw-semibold">Quick select:</span>
                <button type="button" class="sl-preset-chip" data-preset="today">Today (1 day)</button>
                <button type="button" class="sl-preset-chip" data-preset="tomorrow">Tomorrow (1 day)</button>
                <button type="button" class="sl-preset-chip" data-preset="3days">Next 3 Days</button>
                <button type="button" class="sl-preset-chip" data-preset="7days">Next 7 Days</button>
            </div>

            <form id="reservation-form" novalidate>
                <div class="row g-3 mb-3">
                    <div class="col-12 col-sm-6">
                        <label for="res-start-date" class="form-label fw-semibold">
                            Start Date <span class="text-danger">*</span>
                        </label>
                        <input
                            type="date"
                            class="form-control"
                            id="res-start-date"
                            name="startDate"
                            min="${todayIso}"
                            required
                        >
                        <div class="invalid-feedback" id="err-startDate"></div>
                    </div>
                    <div class="col-12 col-sm-6">
                        <label for="res-end-date" class="form-label fw-semibold">
                            End Date <span class="text-danger">*</span>
                        </label>
                        <input
                            type="date"
                            class="form-control"
                            id="res-end-date"
                            name="endDate"
                            min="${todayIso}"
                            required
                        >
                        <div class="invalid-feedback" id="err-endDate"></div>
                    </div>
                </div>

                <div class="sl-duration-box mb-3 d-none" id="res-duration-preview">
                    <i class="bi bi-calendar-range me-1"></i>
                    <span id="res-duration-text"></span>
                </div>

                <div class="mb-3">
                    <label for="res-note" class="form-label fw-semibold">
                        Request Note <span class="text-muted fw-normal small">(Optional)</span>
                    </label>
                    <textarea
                        class="form-control"
                        id="res-note"
                        name="requestNote"
                        rows="3"
                        maxlength="2000"
                        placeholder="Describe your intended educational use, pickup timing, or any helpful context..."
                    ></textarea>
                    <div class="invalid-feedback" id="err-requestNote"></div>
                    <div class="form-text d-flex justify-content-between">
                        <span>Optional. Up to 2,000 characters.</span>
                        <span id="res-note-count">0 / 2000</span>
                    </div>
                </div>

                <div class="d-flex flex-wrap align-items-center gap-2">
                    <button type="submit" class="btn btn-sl-primary" id="res-submit-btn">
                        <span class="spinner-border spinner-border-sm me-2 d-none" id="res-submit-spinner" role="status" aria-hidden="true"></span>
                        <span id="res-submit-text">
                            <i class="bi bi-send me-1"></i>Submit Reservation Request
                        </span>
                    </button>
                    <a href="my-reservations.html" class="btn btn-outline-secondary">
                        <i class="bi bi-calendar-check me-1"></i>My Reservations
                    </a>
                </div>
            </form>
        `;

        bindReservationForm(equipment);
    }

    function bindReservationForm(equipment) {
        const form = document.getElementById("reservation-form");
        const alertBox = document.getElementById("reservation-alert");
        const startInput = document.getElementById("res-start-date");
        const endInput = document.getElementById("res-end-date");
        const noteInput = document.getElementById("res-note");
        const noteCountEl = document.getElementById("res-note-count");
        const durationPreview = document.getElementById("res-duration-preview");
        const durationText = document.getElementById("res-duration-text");
        const submitBtn = document.getElementById("res-submit-btn");
        const submitSpinner = document.getElementById("res-submit-spinner");
        const submitText = document.getElementById("res-submit-text");
        const presetButtons = reservationContentEl.querySelectorAll("[data-preset]");

        const fieldInputs = {
            startDate: startInput,
            endDate: endInput,
            requestNote: noteInput
        };
        const fieldErrorEls = {
            startDate: document.getElementById("err-startDate"),
            endDate: document.getElementById("err-endDate"),
            requestNote: document.getElementById("err-requestNote")
        };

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

        function updateDurationPreview() {
            const start = startInput.value;
            const end = endInput.value;
            const days = ShareLabUI.calculateInclusiveDays(start, end);
            if (days === null) {
                durationPreview.classList.add("d-none");
                return;
            }
            const formattedRange = `${ShareLabUI.formatDate(start)} → ${ShareLabUI.formatDate(end)}`;
            durationText.textContent = days === 1
                ? `${formattedRange} • 1 day (one-day reservation)`
                : `${formattedRange} • ${days} days (inclusive)`;
            durationPreview.classList.remove("d-none");
        }

        function updateNoteCounter() {
            noteCountEl.textContent = `${noteInput.value.length} / 2000`;
        }

        function setSubmitting(isSubmitting) {
            submitBtn.disabled = isSubmitting;
            submitSpinner.classList.toggle("d-none", !isSubmitting);
            submitText.innerHTML = isSubmitting
                ? "Submitting..."
                : `<i class="bi bi-send me-1"></i>Submit Reservation Request`;
        }

        presetButtons.forEach((btn) => {
            btn.addEventListener("click", () => {
                clearValidation();
                const today = ShareLabUI.getTodayIsoDate();
                const preset = btn.getAttribute("data-preset");
                if (preset === "today") {
                    startInput.value = today;
                    endInput.value = today;
                } else if (preset === "tomorrow") {
                    const tmr = ShareLabUI.addDaysIsoDate(today, 1);
                    startInput.value = tmr;
                    endInput.value = tmr;
                } else if (preset === "3days") {
                    const start = ShareLabUI.addDaysIsoDate(today, 1);
                    startInput.value = start;
                    endInput.value = ShareLabUI.addDaysIsoDate(start, 2);
                } else if (preset === "7days") {
                    const start = ShareLabUI.addDaysIsoDate(today, 1);
                    startInput.value = start;
                    endInput.value = ShareLabUI.addDaysIsoDate(start, 6);
                }
                endInput.min = startInput.value || today;
                updateDurationPreview();
            });
        });

        startInput.addEventListener("change", () => {
            const todayIso = ShareLabUI.getTodayIsoDate();
            endInput.min = startInput.value && startInput.value >= todayIso
                ? startInput.value
                : todayIso;
            if (endInput.value && startInput.value && endInput.value < startInput.value) {
                endInput.value = startInput.value;
            }
            updateDurationPreview();
        });

        endInput.addEventListener("change", updateDurationPreview);
        noteInput.addEventListener("input", updateNoteCounter);

        form.addEventListener("submit", async (event) => {
            event.preventDefault();
            clearValidation();
            ShareLabUI.clearAlert(alertBox);

            const todayIso = ShareLabUI.getTodayIsoDate();
            const startDate = startInput.value.trim();
            const endDate = endInput.value.trim();
            const requestNote = noteInput.value.trim();

            let valid = true;
            if (!startDate) {
                setFieldError("startDate", "Please select a start date.");
                valid = false;
            } else if (startDate < todayIso) {
                setFieldError("startDate", "Start date cannot be in the past.");
                valid = false;
            }

            if (!endDate) {
                setFieldError("endDate", "Please select an end date.");
                valid = false;
            } else if (startDate && endDate < startDate) {
                setFieldError("endDate", "End date cannot be before start date.");
                valid = false;
            }

            if (requestNote.length > 2000) {
                setFieldError("requestNote", "Request note must not exceed 2000 characters.");
                valid = false;
            }

            if (!valid) {
                ShareLabUI.showAlert(alertBox, "Please correct the highlighted fields and try again.", "danger");
                return;
            }

            setSubmitting(true);
            try {
                const created = await ShareLabApi.createReservation({
                    equipmentId: equipment.id,
                    startDate,
                    endDate,
                    requestNote: requestNote === "" ? null : requestNote
                });

                form.reset();
                endInput.min = todayIso;
                updateNoteCounter();
                durationPreview.classList.add("d-none");
                loadMyExistingDeviceRequests(equipment.id);

                const rangeText = `${ShareLabUI.formatDate(created.startDate)} – ${ShareLabUI.formatDate(created.endDate)}`;
                alertBox.innerHTML = `
                    <div class="alert alert-success alert-dismissible fade show d-flex align-items-start gap-2 shadow-sm rounded-3" role="alert">
                        <i class="bi bi-check-circle-fill mt-1 flex-shrink-0"></i>
                        <div class="flex-grow-1">
                            <div class="fw-semibold">Reservation request submitted!</div>
                            <div class="small mt-1">
                                Requested dates: <strong>${ShareLabUI.escapeHtml(rangeText)}</strong> • Status:
                                ${ShareLabUI.renderStatusBadge(created.status)}
                            </div>
                            <div class="mt-2">
                                <a href="my-reservations.html" class="alert-link small">
                                    Track this request in My Reservations <i class="bi bi-arrow-right ms-1"></i>
                                </a>
                            </div>
                        </div>
                        <button type="button" class="btn-close" data-bs-dismiss="alert" aria-label="Close"></button>
                    </div>
                `;
            } catch (error) {
                if (error.fieldErrors && typeof error.fieldErrors === "object") {
                    Object.entries(error.fieldErrors).forEach(([field, msg]) => {
                        setFieldError(field, msg);
                    });
                }
                ShareLabUI.showAlert(
                    alertBox,
                    error.message || "Unable to submit reservation request.",
                    "danger",
                    error.fieldErrors
                );
            } finally {
                setSubmitting(false);
            }
        });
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
        if (categoryIconEl) {
            categoryIconEl.innerHTML = ShareLabUI.renderCategoryIcon(equipment.categoryName, "sl-cat-icon-lg");
        }
        nameEl.textContent = equipment.name;
        modelEl.textContent = equipment.model && equipment.model.trim() !== ""
            ? `Model: ${equipment.model}`
            : "Model not specified";
        descriptionEl.textContent = equipment.description;

        statusBadgeEl.innerHTML = ShareLabUI.renderStatusBadge(equipment.status);
        conditionBadgeEl.innerHTML = ShareLabUI.renderConditionBadge(equipment.condition);
        ownOrgBadgeEl.classList.toggle("d-none", !isOwnOrg);

        categoryEl.innerHTML = ShareLabUI.renderCategoryPill(equipment.categoryName);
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
