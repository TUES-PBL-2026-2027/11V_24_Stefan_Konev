/**
 * ShareLab Incoming Reservation Requests Controller (ORG_ADMIN only)
 * Supports status & keyword filtering, approve/reject with confirmation dialogs, and conflict handling.
 */
(function () {
    "use strict";

    const alertContainer = document.getElementById("page-alert");
    const blockedEl = document.getElementById("access-blocked");
    const pageContentEl = document.getElementById("page-content");
    const subtitleEl = document.getElementById("incoming-subtitle");
    const pendingCalloutEl = document.getElementById("pending-callout");
    const refreshBtn = document.getElementById("refresh-btn");
    const searchInput = document.getElementById("incoming-search");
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

        if (pendingCalloutEl) {
            if (counts.PENDING > 0) {
                const label = counts.PENDING === 1 ? "1 pending request awaits" : `${counts.PENDING} pending requests await`;
                pendingCalloutEl.innerHTML = `
                    <div class="sl-card p-3 sl-stat-card-highlight d-flex flex-wrap align-items-center justify-content-between gap-2">
                        <div class="d-flex align-items-center gap-2 small">
                            <span class="sl-stat-icon sl-stat-icon-warning" style="width:2rem;height:2rem;font-size:0.95rem;">
                                <i class="bi bi-bell-fill"></i>
                            </span>
                            <span class="fw-semibold text-dark">${ShareLabUI.escapeHtml(label)} your review.</span>
                        </div>
                        ${activeStatus !== "PENDING"
                            ? `<button type="button" class="btn btn-sm btn-warning fw-semibold" id="focus-pending-btn">Filter Pending</button>`
                            : ""}
                    </div>
                `;
                pendingCalloutEl.classList.remove("d-none");
                const focusBtn = document.getElementById("focus-pending-btn");
                if (focusBtn) {
                    focusBtn.addEventListener("click", () => setActiveTab("PENDING"));
                }
            } else {
                pendingCalloutEl.classList.add("d-none");
                pendingCalloutEl.innerHTML = "";
            }
        }
    }

    function matchesSearch(req, query) {
        if (!query) {
            return true;
        }
        const haystack = [
            req.equipmentName,
            req.equipmentModel,
            req.requestedByFullName,
            req.requestedByEmail,
            req.requestedByOrganizationName,
            req.requestNote
        ]
            .filter(Boolean)
            .join(" ")
            .toLowerCase();
        return haystack.includes(query);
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
                <i class="bi bi-person-check text-primary me-1"></i>Decided by ${ShareLabUI.escapeHtml(req.decidedByFullName || "Admin")}
            </div>
            <div class="small text-muted">${ShareLabUI.formatDateTime(req.decidedAt)}</div>
        `;
    }

    function renderRequests() {
        const query = searchInput ? searchInput.value.trim().toLowerCase() : "";
        const filtered = allRequests.filter((r) => {
            if (activeStatus !== "ALL" && r.status !== activeStatus) {
                return false;
            }
            return matchesSearch(r, query);
        });

        const label = filtered.length === 1 ? "request" : "requests";
        resultsCountEl.textContent = activeStatus === "ALL"
            ? `${filtered.length} ${label} shown`
            : `${filtered.length} ${activeStatus.toLowerCase()} ${label}`;

        if (filtered.length === 0) {
            const isFiltered = (activeStatus !== "ALL" || query !== "") && allRequests.length > 0;
            resultsEl.innerHTML = `
                <div class="sl-empty-state">
                    <i class="bi bi-inbox"></i>
                    <p class="fw-semibold mb-1">
                        ${isFiltered ? "No matching incoming requests" : "No incoming reservation requests"}
                    </p>
                    <p class="small mb-3">
                        ${isFiltered
                            ? "Try clearing the search box or switching status tabs."
                            : "When partner institutions request your organization's equipment, they will appear here."}
                    </p>
                    ${isFiltered
                        ? `<button type="button" class="btn btn-sm btn-outline-secondary" id="clear-incoming-filters">Clear Filters</button>`
                        : ""}
                </div>
            `;
            const clearBtn = document.getElementById("clear-incoming-filters");
            if (clearBtn) {
                clearBtn.addEventListener("click", () => {
                    if (searchInput) {
                        searchInput.value = "";
                    }
                    setActiveTab("ALL");
                });
            }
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

            const rowClass = req.status === "PENDING" ? ` class="sl-row-pending"` : "";

            return `
                <tr${rowClass}>
                    <td class="ps-3 ps-md-4">
                        <a href="equipment-detail.html?id=${encodeURIComponent(req.equipmentId)}" class="fw-semibold text-decoration-none text-dark">
                            ${ShareLabUI.escapeHtml(req.equipmentName)}
                        </a>
                        <div class="small text-muted">${modelText}</div>
                        <div class="mt-1">${ShareLabUI.renderStatusBadge(req.equipmentStatus)}</div>
                    </td>
                    <td>
                        <div class="d-flex align-items-center gap-2">
                            ${ShareLabUI.renderAvatar(req.requestedByFullName, "sl-avatar-sm")}
                            <div>
                                <div class="fw-semibold text-dark">${ShareLabUI.escapeHtml(req.requestedByFullName)}</div>
                                <div class="small text-muted">${ShareLabUI.escapeHtml(req.requestedByEmail)}</div>
                                <div class="small text-secondary"><i class="bi bi-building me-1"></i>${ShareLabUI.escapeHtml(req.requestedByOrganizationName)}</div>
                            </div>
                        </div>
                    </td>
                    <td class="text-nowrap">
                        <div class="fw-semibold">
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
        updateCounts();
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

        if (searchInput) {
            searchInput.addEventListener("input", renderRequests);
        }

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
