/**
 * ShareLab Dashboard Controller
 * Loads live role-aware summary metrics, reservation activity, and recent catalog equipment from the REST API.
 */
(function () {
    "use strict";

    const alertContainer = document.getElementById("page-alert");
    const welcomeAvatar = document.getElementById("welcome-avatar");
    const welcomeTitle = document.getElementById("welcome-title");
    const welcomeSubtitle = document.getElementById("welcome-subtitle");
    const loadingEl = document.getElementById("dashboard-loading");
    const contentEl = document.getElementById("dashboard-content");
    const statsGrid = document.getElementById("stats-grid");
    const quickActionsGrid = document.getElementById("quick-actions-grid");
    const recentContainer = document.getElementById("recent-equipment-container");
    const activityTitle = document.getElementById("activity-title");
    const activitySubtitle = document.getElementById("activity-subtitle");
    const activityLink = document.getElementById("activity-link");
    const activityContainer = document.getElementById("recent-activity-container");

    function renderStatCard({ label, value, detail, icon, iconClass, highlight = false, href = null }) {
        const highlightCls = highlight ? " sl-stat-card-highlight" : "";
        const inner = `
            <div class="d-flex align-items-start justify-content-between gap-3">
                <div>
                    <div class="sl-stat-label mb-1">${ShareLabUI.escapeHtml(label)}</div>
                    <div class="sl-stat-value">${ShareLabUI.escapeHtml(value)}</div>
                    <div class="small text-muted mt-1">${ShareLabUI.escapeHtml(detail)}</div>
                </div>
                <div class="sl-stat-icon ${iconClass}">
                    <i class="bi ${icon}"></i>
                </div>
            </div>
        `;
        if (href) {
            return `
                <div class="col-12 col-sm-6 col-xl-3">
                    <a href="${href}" class="sl-card sl-card-hover sl-stat-card d-block text-decoration-none${highlightCls}">
                        ${inner}
                    </a>
                </div>
            `;
        }
        return `
            <div class="col-12 col-sm-6 col-xl-3">
                <div class="sl-card sl-stat-card${highlightCls}">
                    ${inner}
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
            const modelText = item.model ? ShareLabUI.escapeHtml(item.model) : `<span class="text-muted">Model not specified</span>`;
            return `
                <tr>
                    <td class="ps-3 ps-md-4">
                        <div class="d-flex align-items-center gap-3">
                            ${ShareLabUI.renderCategoryIcon(item.categoryName)}
                            <div>
                                <a href="equipment-detail.html?id=${encodeURIComponent(item.id)}" class="fw-semibold text-decoration-none text-dark">
                                    ${ShareLabUI.escapeHtml(item.name)}
                                </a>
                                <div class="small text-muted">${modelText}</div>
                            </div>
                        </div>
                    </td>
                    <td>${ShareLabUI.renderCategoryPill(item.categoryName)}</td>
                    <td>
                        <span class="small fw-medium">${ShareLabUI.escapeHtml(item.organizationName)}</span>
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

    function renderActivityPanel({ admin, incomingRequests, myReservations }) {
        if (admin) {
            activityTitle.textContent = "Incoming Requests";
            activitySubtitle.textContent = "Requests for your institution's devices";
            activityLink.href = "incoming-requests.html";
            activityLink.textContent = "Manage";

            if (!incomingRequests || incomingRequests.length === 0) {
                activityContainer.innerHTML = `
                    <div class="sl-empty-state py-4">
                        <i class="bi bi-inbox"></i>
                        <p class="fw-semibold small mb-1">No incoming requests yet</p>
                        <p class="small mb-0">Partner requests for your devices will appear here.</p>
                    </div>
                `;
                return;
            }

            const prioritized = [...incomingRequests]
                .sort((a, b) => {
                    if (a.status === "PENDING" && b.status !== "PENDING") {
                        return -1;
                    }
                    if (a.status !== "PENDING" && b.status === "PENDING") {
                        return 1;
                    }
                    return new Date(b.createdAt) - new Date(a.createdAt);
                })
                .slice(0, 4);

            const itemsHtml = prioritized.map((req) => `
                <div class="p-3 border-bottom d-flex align-items-start justify-content-between gap-2 ${req.status === "PENDING" ? "sl-row-pending" : ""}">
                    <div class="min-w-0">
                        <div class="fw-semibold small text-dark text-truncate">${ShareLabUI.escapeHtml(req.equipmentName)}</div>
                        <div class="small text-muted text-truncate">
                            ${ShareLabUI.escapeHtml(req.requestedByFullName)} • ${ShareLabUI.escapeHtml(req.requestedByOrganizationName)}
                        </div>
                        <div class="small text-secondary mt-1">
                            <i class="bi bi-calendar-event me-1"></i>${ShareLabUI.formatDate(req.startDate)} – ${ShareLabUI.formatDate(req.endDate)}
                        </div>
                    </div>
                    <div class="text-end flex-shrink-0">
                        ${ShareLabUI.renderStatusBadge(req.status)}
                    </div>
                </div>
            `).join("");

            activityContainer.innerHTML = `<div>${itemsHtml}</div>`;
            return;
        }

        activityTitle.textContent = "My Recent Requests";
        activitySubtitle.textContent = "Your latest reservation submissions";
        activityLink.href = "my-reservations.html";
        activityLink.textContent = "History";

        if (!myReservations || myReservations.length === 0) {
            activityContainer.innerHTML = `
                <div class="sl-empty-state py-4">
                    <i class="bi bi-calendar2-plus"></i>
                    <p class="fw-semibold small mb-1">No reservations requested yet</p>
                    <p class="small mb-3">Browse partner institutions' devices to submit a request.</p>
                    <a href="equipment.html" class="btn btn-sm btn-outline-primary">Browse Catalog</a>
                </div>
            `;
            return;
        }

        const latest = [...myReservations]
            .sort((a, b) => new Date(b.createdAt) - new Date(a.createdAt))
            .slice(0, 4);

        const itemsHtml = latest.map((res) => `
            <div class="p-3 border-bottom d-flex align-items-start justify-content-between gap-2">
                <div class="min-w-0">
                    <a href="equipment-detail.html?id=${encodeURIComponent(res.equipmentId)}" class="fw-semibold small text-dark text-decoration-none d-block text-truncate">
                        ${ShareLabUI.escapeHtml(res.equipmentName)}
                    </a>
                    <div class="small text-muted text-truncate">${ShareLabUI.escapeHtml(res.equipmentOrganizationName)}</div>
                    <div class="small text-secondary mt-1">
                        <i class="bi bi-calendar-event me-1"></i>${ShareLabUI.formatDate(res.startDate)} – ${ShareLabUI.formatDate(res.endDate)}
                    </div>
                </div>
                <div class="text-end flex-shrink-0 d-flex flex-column align-items-end gap-1">
                    ${ShareLabUI.renderStatusBadge(res.status)}
                    ${res.status === "APPROVED" ? ShareLabUI.renderApprovedPhaseBadge(res.startDate, res.endDate) : ""}
                </div>
            </div>
        `).join("");

        activityContainer.innerHTML = `<div>${itemsHtml}</div>`;
    }

    async function init() {
        const authResult = await ShareLabAuth.requireAuth({ activePage: "dashboard" });
        if (!authResult) {
            return;
        }
        const { user } = authResult;
        const admin = ShareLabAuth.isOrgAdmin(user);

        if (welcomeAvatar) {
            welcomeAvatar.innerHTML = ShareLabUI.renderAvatar(user.fullName, "sl-avatar-lg");
        }
        welcomeTitle.textContent = `Welcome back, ${user.fullName}`;
        welcomeSubtitle.innerHTML = `
            <span class="fw-medium text-dark"><i class="bi bi-building me-1 text-primary"></i>${ShareLabUI.escapeHtml(user.organizationName)}</span>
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
            } else {
                requests.push(ShareLabApi.getOrganizations());
            }

            const results = await Promise.all(requests);
            const activeEquipment = results[0] || [];
            const myReservations = results[1] || [];

            const myPendingCount = myReservations.filter((r) => r.status === "PENDING").length;
            const myApprovedCount = myReservations.filter((r) => r.status === "APPROVED").length;

            let statCards;
            if (admin) {
                const ownEquipment = results[2] || [];
                const incomingRequests = results[3] || [];

                const ownActiveCount = ownEquipment.filter((e) => e.status === "ACTIVE").length;
                const ownInactiveCount = ownEquipment.filter((e) => e.status === "INACTIVE").length;
                const incomingPendingCount = incomingRequests.filter((r) => r.status === "PENDING").length;

                statCards = [
                    renderStatCard({
                        label: "Active Catalog",
                        value: activeEquipment.length,
                        detail: "Devices across active institutions",
                        icon: "bi-laptop",
                        iconClass: "sl-stat-icon-primary",
                        href: "equipment.html"
                    }),
                    renderStatCard({
                        label: "My Reservations",
                        value: myReservations.length,
                        detail: `${myPendingCount} pending • ${myApprovedCount} approved`,
                        icon: "bi-calendar-check",
                        iconClass: "sl-stat-icon-info",
                        href: "my-reservations.html"
                    }),
                    renderStatCard({
                        label: "Our Institution's Devices",
                        value: ownEquipment.length,
                        detail: `${ownActiveCount} active • ${ownInactiveCount} inactive`,
                        icon: "bi-building-gear",
                        iconClass: "sl-stat-icon-success",
                        href: "equipment.html?view=mine"
                    }),
                    renderStatCard({
                        label: "Incoming Requests",
                        value: incomingRequests.length,
                        detail: incomingPendingCount > 0
                            ? `${incomingPendingCount} awaiting your decision`
                            : "All requests reviewed",
                        icon: "bi-inbox",
                        iconClass: "sl-stat-icon-warning",
                        highlight: incomingPendingCount > 0,
                        href: "incoming-requests.html"
                    })
                ];

                renderActivityPanel({ admin: true, incomingRequests, myReservations });
            } else {
                const activeOrgs = results[2] || [];
                const reservableCount = activeEquipment.filter((e) => e.organizationId !== user.organizationId).length;

                statCards = [
                    renderStatCard({
                        label: "Active Catalog",
                        value: activeEquipment.length,
                        detail: `${reservableCount} from partner institutions`,
                        icon: "bi-laptop",
                        iconClass: "sl-stat-icon-primary",
                        href: "equipment.html"
                    }),
                    renderStatCard({
                        label: "Active Institutions",
                        value: activeOrgs.length,
                        detail: "Participating schools & universities",
                        icon: "bi-buildings",
                        iconClass: "sl-stat-icon-success",
                        href: "equipment.html"
                    }),
                    renderStatCard({
                        label: "Pending Requests",
                        value: myPendingCount,
                        detail: "Awaiting administrator review",
                        icon: "bi-clock-history",
                        iconClass: "sl-stat-icon-warning",
                        href: "my-reservations.html"
                    }),
                    renderStatCard({
                        label: "Approved Reservations",
                        value: myApprovedCount,
                        detail: `${myReservations.length} total requests submitted`,
                        icon: "bi-calendar2-check",
                        iconClass: "sl-stat-icon-info",
                        href: "my-reservations.html"
                    })
                ];

                renderActivityPanel({ admin: false, incomingRequests: [], myReservations });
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
