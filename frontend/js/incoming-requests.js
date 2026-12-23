/**
 * ShareLab Incoming Reservation Requests Controller (ORG_ADMIN only)
 * Supports status filtering, approve/reject with confirmation dialogs, and conflict handling.
 */
(function () {
    "use strict";

    const alertContainer = document.getElementById("page-alert");
    const blockedEl = document.getElementById("access-blocked");
    const pageContentEl = document.getElementById("page-content");
    const subtitleEl = document.getElementById("incoming-subtitle");
    const refreshBtn = document.getElementById("refresh-btn");
    const resultsCountEl = document.getElementById("results-count");
    const loadingEl = document.getElementById("requests-loading");
    const resultsEl = document.getElementById("requests-results");
    const tabButtons = document.querySelectorAll("#status-tabs [data-status]");

    let allRequests = [];
    let activeStatus = "ALL";
    let decisionInFlight = false;

    function updateCounts() {
        const counts = {
            ALL: allRequests.length,
            PENDING: 0,
            APPROVED: 0,
            REJECTED: 0
        };

        allRequests.forEach((r) => {
            if (counts[r.status] !== undefined) {
                counts[r.status] += 1;
            }
        });

        Object.entries(counts).forEach(([key, value]) => {
            const el = document.getElementById(`count-${key}`);
            if (el) {
                el.textContent = String(value);
            }
        });
    }

    function renderDecisionColumn(req) {
        if (req.status === "PENDING") {
            const isEquipmentInactive = req.equipmentStatus === "INACTIVE";
            const approveDisabledAttr = isEquipmentInactive
                ? `disabled title="Cannot approve while equipment is INACTIVE"`
                : "";
            const inactiveHint = isEquipmentInactive
                ? `<div class="small text-muted mt-1"><i class="bi bi-info-circle me-1"></i>Device inactive — cannot approve</div>`
                : "";

            return `
                <div class="d-flex flex-wrap justify-content-end gap-2">
                    <button
                        type="button"
                        class="btn btn-sm btn-success"
                        data-action="approve"
                        data-id="${ShareLabUI.escapeHtml(req.id)}"
                        ${approveDisabledAttr}
                    >
                        <i class="bi bi-check-lg me-1"></i>Approve
                    </button>
                    <button
                        type="button"
                        class="btn btn-sm btn-outline-danger"
                        data-action="reject"
                        data-id="${ShareLabUI.escapeHtml(req.id)}"
                    >
                        <i class="bi bi-x-lg me-1"></i>Reject
                    </button>
                </div>
                ${inactiveHint}
            `;
        }

        return `
            <div class="small text-dark">
                Decided by ${ShareLabUI.escapeHtml(req.decidedByFullName || "Admin")}
            </div>
            <div class="small text-muted">${ShareLabUI.formatDateTime(req.decidedAt)}</div>
        `;
    }

    function renderRequests() {
        const filtered = activeStatus === "ALL"
            ? allRequests
            : allRequests.filter((r) => r.status === activeStatus);

        const label = filtered.length === 1 ? "request" : "requests";
        resultsCountEl.textContent = activeStatus === "ALL"
            ? `${filtered.length} total ${label}`
            : `${filtered.length} ${activeStatus.toLowerCase()} ${label}`;

        if (filtered.length === 0) {
            const isFiltered = activeStatus !== "ALL" && allRequests.length > 0;
            resultsEl.innerHTML = `
                <div class="sl-empty-state">
                    <i class="bi bi-inbox"></i>
                    <p class="fw-semibold mb-1">
                        ${isFiltered ? `No ${activeStatus.toLowerCase()} incoming requests` : "No incoming reservation requests"}
                    </p>
                    <p class="small mb-0">
                        ${isFiltered
                            ? "Switch status tabs to inspect other requests."
                            : "When partner institutions request your organization's equipment, they will appear here."}
                    </p>
                </div>
            `;
            return;
        }

        const rows = filtered.map((req) => {
            const modelText = req.equipmentModel
                ? ShareLabUI.escapeHtml(req.equipmentModel)
                : "Model not specified";

            const days = ShareLabUI.calculateInclusiveDays(req.startDate, req.endDate);
            const daysLabel = days === null
                ? ""
                : `<div class="small text-muted">${days === 1 ? "1 day" : `${days} days`} (inclusive)</div>`;

            const phaseBadge = req.status === "APPROVED"
                ? `<div class="mt-1">${ShareLabUI.renderApprovedPhaseBadge(req.startDate, req.endDate)}</div>`
                : "";

            const noteHtml = req.requestNote && req.requestNote.trim() !== ""
                ? `<div class="small text-secondary sl-note-preview">${ShareLabUI.escapeHtml(req.requestNote)}</div>`
                : `<span class="text-muted small">—</span>`;

            return `
                <tr>
                    <td class="ps-3 ps-md-4">
                        <a href="equipment-detail.html?id=${encodeURIComponent(req.equipmentId)}" class="fw-semibold text-decoration-none text-dark">
                            ${ShareLabUI.escapeHtml(req.equipmentName)}
                        </a>
                        <div class="small text-muted">${modelText}</div>
                        <div class="mt-1">${ShareLabUI.renderStatusBadge(req.equipmentStatus)}</div>
                    </td>
                    <td>
                        <div class="fw-medium">${ShareLabUI.escapeHtml(req.requestedByFullName)}</div>
                        <div class="small text-muted">${ShareLabUI.escapeHtml(req.requestedByEmail)}</div>
                        <div class="small text-secondary">${ShareLabUI.escapeHtml(req.requestedByOrganizationName)}</div>
                    </td>
                    <td class="text-nowrap">
                        <div class="fw-medium">
                            ${ShareLabUI.formatDate(req.startDate)} – ${ShareLabUI.formatDate(req.endDate)}
                        </div>
                        ${daysLabel}
                        <div class="small text-muted">Requested ${ShareLabUI.formatDateTime(req.createdAt)}</div>
                    </td>
                    <td>${noteHtml}</td>
                    <td>
                        ${ShareLabUI.renderStatusBadge(req.status)}
                        ${phaseBadge}
                    </td>
                    <td class="text-end pe-3 pe-md-4">${renderDecisionColumn(req)}</td>
                </tr>
            `;
        }).join("");

        resultsEl.innerHTML = `
            <div class="table-responsive">
                <table class="table sl-table table-hover mb-0">
                    <thead>
                        <tr>
                            <th class="ps-3 ps-md-4">Device</th>
                            <th>Requester</th>
                            <th>Date Range</th>
                            <th>Note</th>
                            <th>Status</th>
                            <th class="text-end pe-3 pe-md-4">Decision / Actions</th>
                        </tr>
                    </thead>
                    <tbody>${rows}</tbody>
                </table>
            </div>
        `;
    }

    function setActiveTab(status) {
        activeStatus = status;
        tabButtons.forEach((btn) => {
            const isSelected = btn.getAttribute("data-status") === status;
            btn.classList.toggle("active", isSelected);
            btn.setAttribute("aria-selected", String(isSelected));
        });
        renderRequests();
    }

    async function loadRequests({ preserveAlert = false } = {}) {
        loadingEl.classList.remove("d-none");
        resultsEl.classList.add("d-none");
        refreshBtn.disabled = true;
        if (!preserveAlert) {
            ShareLabUI.clearAlert(alertContainer);
        }

        try {
            allRequests = await ShareLabApi.getIncomingReservations() || [];
            updateCounts();
            renderRequests();
            loadingEl.classList.add("d-none");
            resultsEl.classList.remove("d-none");
        } catch (error) {
            loadingEl.classList.add("d-none");
            resultsCountEl.textContent = "Failed to load requests";
            ShareLabUI.showAlert(
                alertContainer,
                error.message || "Unable to load incoming reservation requests.",
                "danger"
            );
        } finally {
            refreshBtn.disabled = false;
        }
    }

    async function handleDecision(action, id) {
        if (decisionInFlight) {
            return;
        }
        const req = allRequests.find((r) => String(r.id) === String(id));
        if (!req || req.status !== "PENDING") {
            return;
        }

        const isApprove = action === "approve";
        if (isApprove && req.equipmentStatus === "INACTIVE") {
            ShareLabUI.showAlert(
                alertContainer,
                "Cannot approve a reservation while the equipment is INACTIVE.",
                "warning"
            );
            return;
        }

        const dateRange = `${ShareLabUI.formatDate(req.startDate)} – ${ShareLabUI.formatDate(req.endDate)}`;
        const confirmed = await ShareLabUI.confirmAction({
            title: isApprove ? "Approve Reservation Request" : "Reject Reservation Request",
            message: isApprove
                ? `Approve "${req.equipmentName}" for ${req.requestedByFullName} (${req.requestedByOrganizationName}) from ${dateRange}?`
                : `Reject the reservation request for "${req.equipmentName}" from ${req.requestedByFullName} (${dateRange})? This action cannot be undone.`,
            confirmText: isApprove ? "Approve Request" : "Reject Request",
            confirmVariant: isApprove ? "success" : "danger"
        });

        if (!confirmed) {
            return;
        }

        decisionInFlight = true;
        ShareLabUI.clearAlert(alertContainer);

        try {
            if (isApprove) {
                await ShareLabApi.approveReservation(req.id);
                ShareLabUI.showAlert(
                    alertContainer,
                    `Approved reservation for "${req.equipmentName}" (${dateRange}).`,
                    "success"
                );
            } else {
                await ShareLabApi.rejectReservation(req.id);
                ShareLabUI.showAlert(
                    alertContainer,
                    `Rejected reservation for "${req.equipmentName}" (${dateRange}).`,
                    "success"
                );
            }
            await loadRequests({ preserveAlert: true });
        } catch (error) {
            const alertType = error.status === 409 ? "warning" : "danger";
            ShareLabUI.showAlert(
                alertContainer,
                error.message || `Failed to ${action} reservation request.`,
                alertType
            );
        } finally {
            decisionInFlight = false;
        }
    }

    async function init() {
        const authResult = await ShareLabAuth.requireAuth({
            activePage: "incoming-requests",
            requireOrgAdmin: true
        });
        if (!authResult) {
            return;
        }
        if (!authResult.authorized) {
            blockedEl.classList.remove("d-none");
            return;
        }

        subtitleEl.textContent = `Approve or reject reservation requests for equipment owned by ${authResult.user.organizationName}.`;
        pageContentEl.classList.remove("d-none");
        ShareLabUI.consumeFlashMessage(alertContainer);

        tabButtons.forEach((btn) => {
            btn.addEventListener("click", () => {
                setActiveTab(btn.getAttribute("data-status"));
            });
        });

        resultsEl.addEventListener("click", (event) => {
            const btn = event.target.closest("button[data-action][data-id]");
            if (!btn || btn.disabled) {
                return;
            }
            handleDecision(btn.getAttribute("data-action"), btn.getAttribute("data-id"));
        });

        refreshBtn.addEventListener("click", () => loadRequests());
        await loadRequests();
    }

    document.addEventListener("DOMContentLoaded", init);
})();
