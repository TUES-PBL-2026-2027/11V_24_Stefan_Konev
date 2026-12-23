/**
 * ShareLab Dashboard Controller
 * Loads live role-aware summary metrics and recent catalog equipment from the REST API.
 */
(function () {
    "use strict";

    const alertContainer = document.getElementById("page-alert");
    const welcomeTitle = document.getElementById("welcome-title");
    const welcomeSubtitle = document.getElementById("welcome-subtitle");
    const loadingEl = document.getElementById("dashboard-loading");
    const contentEl = document.getElementById("dashboard-content");
    const statsGrid = document.getElementById("stats-grid");
    const quickActionsGrid = document.getElementById("quick-actions-grid");
    const recentContainer = document.getElementById("recent-equipment-container");

    function renderStatCard({ label, value, detail, icon, iconClass }) {
        return `
            <div class="col-12 col-sm-6 col-xl-3">
                <div class="sl-card sl-stat-card d-flex align-items-start justify-content-between gap-3">
                    <div>
                        <div class="sl-stat-label mb-1">${ShareLabUI.escapeHtml(label)}</div>
                        <div class="sl-stat-value">${ShareLabUI.escapeHtml(value)}</div>
                        <div class="small text-muted mt-1">${ShareLabUI.escapeHtml(detail)}</div>
                    </div>
                    <div class="sl-stat-icon ${iconClass}">
                        <i class="bi ${icon}"></i>
                    </div>
                </div>
            </div>
        `;
    }

    function renderQuickAction({ href, title, description, icon }) {
        return `
            <div class="col-12 col-md-6 col-xl-4">
                <a href="${href}" class="sl-card sl-card-hover sl-action-tile">
                    <div class="sl-action-icon">
                        <i class="bi ${icon}"></i>
                    </div>
                    <div>
                        <div class="fw-bold text-dark mb-1">${ShareLabUI.escapeHtml(title)}</div>
                        <div class="small text-muted">${ShareLabUI.escapeHtml(description)}</div>
                    </div>
                </a>
            </div>
        `;
    }

    function renderRecentEquipment(items, user) {
        if (!items || items.length === 0) {
            recentContainer.innerHTML = `
                <div class="sl-empty-state">
                    <i class="bi bi-box-seam"></i>
                    <p class="fw-semibold mb-1">No active equipment published yet</p>
                    <p class="small mb-3">Be the first to share a physical device with partner institutions.</p>
                    <a href="equipment-form.html" class="btn btn-sm btn-sl-primary">
                        <i class="bi bi-plus-circle me-1"></i>Publish Equipment
                    </a>
                </div>
            `;
            return;
        }

        const recent = [...items]
            .sort((a, b) => new Date(b.createdAt) - new Date(a.createdAt))
            .slice(0, 5);

        const rows = recent.map((item) => {
            const isOwnOrg = item.organizationId === user.organizationId;
            const ownBadge = isOwnOrg
                ? `<span class="sl-badge sl-badge-own-org ms-1">Your Org</span>`
                : "";
            const modelText = item.model ? ShareLabUI.escapeHtml(item.model) : `<span class="text-muted">—</span>`;
            return `
                <tr>
                    <td class="ps-3 ps-md-4">
                        <a href="equipment-detail.html?id=${encodeURIComponent(item.id)}" class="fw-semibold text-decoration-none text-dark">
                            ${ShareLabUI.escapeHtml(item.name)}
                        </a>
                        <div class="small text-muted">${modelText}</div>
                    </td>
                    <td>${ShareLabUI.escapeHtml(item.categoryName)}</td>
                    <td>
                        ${ShareLabUI.escapeHtml(item.organizationName)}
                        ${ownBadge}
                    </td>
                    <td>${ShareLabUI.renderConditionBadge(item.condition)}</td>
                    <td class="text-end pe-3 pe-md-4">
                        <a href="equipment-detail.html?id=${encodeURIComponent(item.id)}" class="btn btn-sm btn-outline-secondary">
                            Details
                        </a>
                    </td>
                </tr>
            `;
        }).join("");

        recentContainer.innerHTML = `
            <div class="table-responsive">
                <table class="table sl-table table-hover mb-0">
                    <thead>
                        <tr>
                            <th class="ps-3 ps-md-4">Device</th>
                            <th>Category</th>
                            <th>Institution</th>
                            <th>Condition</th>
                            <th class="text-end pe-3 pe-md-4">Action</th>
                        </tr>
                    </thead>
                    <tbody>${rows}</tbody>
                </table>
            </div>
        `;
    }

    async function init() {
        const authResult = await ShareLabAuth.requireAuth({ activePage: "dashboard" });
        if (!authResult) {
            return;
        }
        const { user } = authResult;
        const admin = ShareLabAuth.isOrgAdmin(user);

        welcomeTitle.textContent = `Welcome back, ${user.fullName}`;
        welcomeSubtitle.innerHTML = `
            <span>${ShareLabUI.escapeHtml(user.organizationName)}</span>
            <span class="text-muted">•</span>
            <span>${ShareLabUI.escapeHtml(ShareLabUI.formatOrgType(user.organizationType))}</span>
            ${ShareLabUI.renderRoleBadge(user.role)}
        `;

        ShareLabUI.consumeFlashMessage(alertContainer);

        try {
            const requests = [
                ShareLabApi.searchEquipment(),
                ShareLabApi.getMyReservations()
            ];
            if (admin) {
                requests.push(
                    ShareLabApi.getMyOrgEquipment(),
                    ShareLabApi.getIncomingReservations()
                );
            }

            const results = await Promise.all(requests);
            const activeEquipment = results[0] || [];
            const myReservations = results[1] || [];

            const myPendingCount = myReservations.filter((r) => r.status === "PENDING").length;
            const myApprovedCount = myReservations.filter((r) => r.status === "APPROVED").length;

            const statCards = [
                renderStatCard({
                    label: "Active Catalog Equipment",
                    value: activeEquipment.length,
                    detail: "Available to browse across active orgs",
                    icon: "bi-laptop",
                    iconClass: "sl-stat-icon-primary"
                }),
                renderStatCard({
                    label: "My Reservations",
                    value: myReservations.length,
                    detail: `${myPendingCount} pending • ${myApprovedCount} approved`,
                    icon: "bi-calendar-check",
                    iconClass: "sl-stat-icon-info"
                })
            ];

            if (admin) {
                const ownEquipment = results[2] || [];
                const incomingRequests = results[3] || [];

                const ownActiveCount = ownEquipment.filter((e) => e.status === "ACTIVE").length;
                const ownInactiveCount = ownEquipment.filter((e) => e.status === "INACTIVE").length;
                const incomingPendingCount = incomingRequests.filter((r) => r.status === "PENDING").length;

                statCards.push(
                    renderStatCard({
                        label: "My Organization's Devices",
                        value: ownEquipment.length,
                        detail: `${ownActiveCount} active • ${ownInactiveCount} inactive`,
                        icon: "bi-building-gear",
                        iconClass: "sl-stat-icon-success"
                    }),
                    renderStatCard({
                        label: "Incoming Requests",
                        value: incomingRequests.length,
                        detail: `${incomingPendingCount} awaiting decision`,
                        icon: "bi-inbox",
                        iconClass: "sl-stat-icon-warning"
                    })
                );
            }

            statsGrid.innerHTML = statCards.join("");

            const quickActions = [
                {
                    href: "equipment.html",
                    title: "Browse Equipment Catalog",
                    description: "Search and filter active devices by name, category, and institution.",
                    icon: "bi-search"
                },
                {
                    href: "equipment-form.html",
                    title: "Publish New Equipment",
                    description: "Register a physical device owned by your organization for sharing.",
                    icon: "bi-plus-circle"
                },
                {
                    href: "my-reservations.html",
                    title: "My Reservations",
                    description: "Track your pending, approved, and rejected reservation requests.",
                    icon: "bi-calendar-check"
                }
            ];

            if (admin) {
                quickActions.push(
                    {
                        href: "equipment.html?view=mine",
                        title: "Manage Own Equipment",
                        description: "Edit details, deactivate, or reactivate devices owned by your organization.",
                        icon: "bi-pencil-square"
                    },
                    {
                        href: "incoming-requests.html",
                        title: "Incoming Reservation Requests",
                        description: "Review, approve, or reject requests for your organization's equipment.",
                        icon: "bi-inbox"
                    },
                    {
                        href: "users.html",
                        title: "User Management",
                        description: "Create and manage MEMBER accounts within your organization.",
                        icon: "bi-people"
                    },
                    {
                        href: "organization.html",
                        title: "Organization Profile",
                        description: "View and update your institution's contact details and address.",
                        icon: "bi-building"
                    }
                );
            }

            quickActionsGrid.innerHTML = quickActions.map(renderQuickAction).join("");
            renderRecentEquipment(activeEquipment, user);

            loadingEl.classList.add("d-none");
            contentEl.classList.remove("d-none");
        } catch (error) {
            loadingEl.classList.add("d-none");
            ShareLabUI.showAlert(
                alertContainer,
                error.message || "Unable to load dashboard summary data.",
                "danger"
            );
        }
    }

    document.addEventListener("DOMContentLoaded", init);
})();
