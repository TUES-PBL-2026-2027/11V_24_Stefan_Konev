/**
 * ShareLab My Reservations Controller
 * Displays the authenticated user's full reservation request history with status & keyword filtering.
 */
(function () {
    "use strict";

    const alertContainer = document.getElementById("page-alert");
    const refreshBtn = document.getElementById("refresh-btn");
    const searchInput = document.getElementById("reservation-search");
    const resultsCountEl = document.getElementById("results-count");
    const loadingEl = document.getElementById("reservations-loading");
    const resultsEl = document.getElementById("reservations-results");
    const tabButtons = document.querySelectorAll("#status-tabs [data-status]");

    let allReservations = [];
    let activeStatus = "ALL";

    function updateCounts() {
        const counts = {
            ALL: allReservations.length,
            PENDING: 0,
            APPROVED: 0,
            REJECTED: 0
        };

        allReservations.forEach((r) => {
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

    function matchesSearch(res, query) {
        if (!query) {
            return true;
        }
        const haystack = [
            res.equipmentName,
            res.equipmentModel,
            res.equipmentOrganizationName,
            res.requestNote
        ]
            .filter(Boolean)
            .join(" ")
            .toLowerCase();
        return haystack.includes(query);
    }

    function renderReservations() {
        const query = searchInput ? searchInput.value.trim().toLowerCase() : "";
        const filtered = allReservations.filter((r) => {
            if (activeStatus !== "ALL" && r.status !== activeStatus) {
                return false;
            }
            return matchesSearch(r, query);
        });

        const label = filtered.length === 1 ? "reservation" : "reservations";
        resultsCountEl.textContent = activeStatus === "ALL"
            ? `${filtered.length} ${label} shown`
            : `${filtered.length} ${activeStatus.toLowerCase()} ${label}`;

        if (filtered.length === 0) {
            const isFiltered = (activeStatus !== "ALL" || query !== "") && allReservations.length > 0;
            resultsEl.innerHTML = `
                <div class="sl-empty-state">
                    <i class="bi bi-calendar-x"></i>
                    <p class="fw-semibold mb-1">
                        ${isFiltered ? "No matching reservations found" : "No reservation requests yet"}
                    </p>
                    <p class="small mb-3">
                        ${isFiltered
                            ? "Try clearing the search box or switching to another status filter."
                            : "Browse available equipment from partner institutions to submit your first request."}
                    </p>
                    ${isFiltered
                        ? `<button type="button" class="btn btn-sm btn-outline-secondary" id="show-all-btn">Clear Filters</button>`
                        : `<a href="equipment.html" class="btn btn-sm btn-sl-primary"><i class="bi bi-search me-1"></i>Browse Equipment</a>`}
                </div>
            `;
            const showAllBtn = document.getElementById("show-all-btn");
            if (showAllBtn) {
                showAllBtn.addEventListener("click", () => {
                    if (searchInput) {
                        searchInput.value = "";
                    }
                    setActiveTab("ALL");
                });
            }
            return;
        }

        const rows = filtered.map((res) => {
            const modelText = res.equipmentModel
                ? ShareLabUI.escapeHtml(res.equipmentModel)
                : "Model not specified";
            const inactiveBadge = res.equipmentStatus === "INACTIVE"
                ? `<div class="mt-1">${ShareLabUI.renderStatusBadge("INACTIVE")}</div>`
                : "";

            const days = ShareLabUI.calculateInclusiveDays(res.startDate, res.endDate);
            const daysLabel = days === null
                ? ""
                : `<div class="small text-muted">${days === 1 ? "1 day" : `${days} days`} (inclusive)</div>`;

            const phaseBadge = res.status === "APPROVED"
                ? `<div class="mt-1">${ShareLabUI.renderApprovedPhaseBadge(res.startDate, res.endDate)}</div>`
                : "";

            const noteHtml = res.requestNote && res.requestNote.trim() !== ""
                ? `<div class="small text-secondary sl-note-preview">${ShareLabUI.escapeHtml(res.requestNote)}</div>`
                : `<span class="text-muted small">—</span>`;

            const decisionHtml = res.decidedAt
                ? `<div class="small text-dark mt-1">
                       <i class="bi bi-person-check me-1 text-primary"></i>Decided by ${ShareLabUI.escapeHtml(res.decidedByFullName || "Admin")}
                   </div>
                   <div class="small text-muted">${ShareLabUI.formatDateTime(res.decidedAt)}</div>`
                : `<div class="small text-muted mt-1"><i class="bi bi-hourglass-split me-1"></i>Awaiting administrator review</div>`;

            return `
                <tr>
                    <td class="ps-3 ps-md-4">
                        <a href="equipment-detail.html?id=${encodeURIComponent(res.equipmentId)}" class="fw-semibold text-decoration-none text-dark">
                            ${ShareLabUI.escapeHtml(res.equipmentName)}
                        </a>
                        <div class="small text-muted">${modelText}</div>
                        ${inactiveBadge}
                    </td>
                    <td>
                        <span class="fw-medium"><i class="bi bi-building text-muted me-1"></i>${ShareLabUI.escapeHtml(res.equipmentOrganizationName)}</span>
                    </td>
                    <td class="text-nowrap">
                        <div class="fw-semibold">
                            ${ShareLabUI.formatDate(res.startDate)} – ${ShareLabUI.formatDate(res.endDate)}
                        </div>
                        ${daysLabel}
                    </td>
                    <td>
                        ${ShareLabUI.renderStatusBadge(res.status)}
                        ${phaseBadge}
                    </td>
                    <td>${noteHtml}</td>
                    <td class="pe-3 pe-md-4">
                        <div class="small text-muted">Requested ${ShareLabUI.formatDateTime(res.createdAt)}</div>
                        ${decisionHtml}
                    </td>
                </tr>
            `;
        }).join("");

        resultsEl.innerHTML = `
            <div class="table-responsive">
                <table class="table sl-table table-hover mb-0">
                    <thead>
                        <tr>
                            <th class="ps-3 ps-md-4">Device</th>
                            <th>Institution</th>
                            <th>Date Range</th>
                            <th>Status</th>
                            <th>Note</th>
                            <th class="pe-3 pe-md-4">Timeline &amp; Decision</th>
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
        renderReservations();
    }

    async function loadReservations() {
        loadingEl.classList.remove("d-none");
        resultsEl.classList.add("d-none");
        refreshBtn.disabled = true;
        ShareLabUI.clearAlert(alertContainer);

        try {
            allReservations = await ShareLabApi.getMyReservations() || [];
            updateCounts();
            renderReservations();
            loadingEl.classList.add("d-none");
            resultsEl.classList.remove("d-none");
        } catch (error) {
            loadingEl.classList.add("d-none");
            resultsCountEl.textContent = "Failed to load reservations";
            ShareLabUI.showAlert(
                alertContainer,
                error.message || "Unable to load your reservations.",
                "danger"
            );
        } finally {
            refreshBtn.disabled = false;
        }
    }

    async function init() {
        const authResult = await ShareLabAuth.requireAuth({ activePage: "my-reservations" });
        if (!authResult) {
            return;
        }

        ShareLabUI.consumeFlashMessage(alertContainer);

        tabButtons.forEach((btn) => {
            btn.addEventListener("click", () => {
                setActiveTab(btn.getAttribute("data-status"));
            });
        });

        if (searchInput) {
            searchInput.addEventListener("input", renderReservations);
        }

        refreshBtn.addEventListener("click", loadReservations);
        await loadReservations();
    }

    document.addEventListener("DOMContentLoaded", init);
})();
