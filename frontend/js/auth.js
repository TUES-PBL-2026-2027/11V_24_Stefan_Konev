/**
 * ShareLab Authentication Guard, Role-Aware Navbar & Shared UI Helpers
 */
(function (global) {
    "use strict";

    const TOKEN_KEY = "sharelab_token";
    const USER_KEY = "sharelab_user";
    const FLASH_KEY = "sharelab_flash";
    const CONFIRM_MODAL_ID = "sl-confirm-modal";

    const AVATAR_TONES = [
        "sl-avatar-indigo",
        "sl-avatar-sky",
        "sl-avatar-emerald",
        "sl-avatar-amber",
        "sl-avatar-violet"
    ];

    // --- Shared UI & Formatting Utilities ---

    function escapeHtml(value) {
        if (value === null || value === undefined) {
            return "";
        }
        return String(value)
            .replace(/&/g, "&amp;")
            .replace(/</g, "&lt;")
            .replace(/>/g, "&gt;")
            .replace(/"/g, "&quot;")
            .replace(/'/g, "&#39;");
    }

    function getInitials(fullName) {
        if (!fullName || typeof fullName !== "string") {
            return "SL";
        }
        const parts = fullName.trim().split(/\s+/).filter(Boolean);
        if (parts.length === 0) {
            return "SL";
        }
        if (parts.length === 1) {
            return parts[0].slice(0, 2).toUpperCase();
        }
        return (parts[0][0] + parts[parts.length - 1][0]).toUpperCase();
    }

    function renderAvatar(fullName, sizeClass = "") {
        const initials = escapeHtml(getInitials(fullName));
        const str = String(fullName || "");
        let hash = 0;
        for (let i = 0; i < str.length; i += 1) {
            hash = (hash * 31 + str.charCodeAt(i)) | 0;
        }
        const tone = AVATAR_TONES[Math.abs(hash) % AVATAR_TONES.length];
        const extra = sizeClass ? ` ${sizeClass}` : "";
        return `<span class="sl-avatar ${tone}${extra}" aria-hidden="true">${initials}</span>`;
    }

    function getCategoryMeta(categoryName) {
        const normalized = String(categoryName || "").trim().toLowerCase();
        if (normalized.includes("laptop")) {
            return { icon: "bi-laptop", toneClass: "sl-cat-laptops" };
        }
        if (normalized.includes("printer")) {
            return { icon: "bi-layers-half", toneClass: "sl-cat-printers" };
        }
        if (normalized.includes("camera")) {
            return { icon: "bi-camera", toneClass: "sl-cat-cameras" };
        }
        if (normalized.includes("projector")) {
            return { icon: "bi-projector", toneClass: "sl-cat-projectors" };
        }
        if (normalized.includes("monitor")) {
            return { icon: "bi-display", toneClass: "sl-cat-monitors" };
        }
        return { icon: "bi-cpu", toneClass: "sl-cat-other" };
    }

    function renderCategoryIcon(categoryName, sizeClass = "") {
        const meta = getCategoryMeta(categoryName);
        const extra = sizeClass ? ` ${sizeClass}` : "";
        return `<span class="sl-cat-icon ${meta.toneClass}${extra}" aria-hidden="true"><i class="bi ${meta.icon}"></i></span>`;
    }

    function renderCategoryPill(categoryName) {
        const meta = getCategoryMeta(categoryName);
        return `<span class="sl-cat-pill"><i class="bi ${meta.icon} text-primary"></i>${escapeHtml(categoryName || "Uncategorized")}</span>`;
    }

    function showAlert(container, message, type = "danger", fieldErrors = null) {
        if (!container) {
            return;
        }
        const allowedTypes = new Set(["success", "danger", "warning", "info"]);
        const safeType = allowedTypes.has(type) ? type : "info";
        const iconMap = {
            success: "bi-check-circle-fill",
            danger: "bi-exclamation-triangle-fill",
            warning: "bi-exclamation-circle-fill",
            info: "bi-info-circle-fill"
        };

        let detailsHtml = "";
        if (fieldErrors && typeof fieldErrors === "object") {
            const entries = Object.entries(fieldErrors);
            if (entries.length > 0) {
                const items = entries
                    .map(([field, errMsg]) => `<li><strong>${escapeHtml(field)}:</strong> ${escapeHtml(errMsg)}</li>`)
                    .join("");
                detailsHtml = `<ul class="mb-0 mt-2 small">${items}</ul>`;
            }
        }

        container.innerHTML = `
            <div class="alert alert-${safeType} alert-dismissible fade show d-flex align-items-start gap-2 shadow-sm rounded-3" role="alert">
                <i class="bi ${iconMap[safeType]} mt-1 flex-shrink-0"></i>
                <div class="flex-grow-1">
                    <div>${escapeHtml(message)}</div>
                    ${detailsHtml}
                </div>
                <button type="button" class="btn-close" data-bs-dismiss="alert" aria-label="Close"></button>
            </div>
        `;
    }

    function clearAlert(container) {
        if (container) {
            container.innerHTML = "";
        }
    }

    function setFlashMessage(message, type = "success") {
        try {
            global.sessionStorage.setItem(FLASH_KEY, JSON.stringify({ message, type }));
        } catch {
            // Ignore storage quota errors
        }
    }

    function consumeFlashMessage(container) {
        if (!container) {
            return;
        }
        let raw;
        try {
            raw = global.sessionStorage.getItem(FLASH_KEY);
            if (!raw) {
                return;
            }
            global.sessionStorage.removeItem(FLASH_KEY);
        } catch {
            return;
        }
        try {
            const parsed = JSON.parse(raw);
            if (parsed && parsed.message) {
                showAlert(container, parsed.message, parsed.type || "success");
            }
        } catch {
            // Ignore malformed flash payload
        }
    }

    function formatCondition(condition) {
        const labels = {
            NEW: "New",
            VERY_GOOD: "Very Good",
            GOOD: "Good",
            FAIR: "Fair"
        };
        return labels[condition] || condition || "Unknown";
    }

    function formatOrgType(type) {
        const labels = {
            SCHOOL: "School",
            UNIVERSITY: "University",
            OTHER: "Other Organization"
        };
        return labels[type] || type || "Organization";
    }

    function getTodayIsoDate() {
        const now = new Date();
        const year = now.getFullYear();
        const month = String(now.getMonth() + 1).padStart(2, "0");
        const day = String(now.getDate()).padStart(2, "0");
        return `${year}-${month}-${day}`;
    }

    function addDaysIsoDate(baseIsoDate, daysToAdd) {
        const base = parseIsoDateLocal(baseIsoDate);
        if (!base) {
            return getTodayIsoDate();
        }
        base.setDate(base.getDate() + Number(daysToAdd || 0));
        const year = base.getFullYear();
        const month = String(base.getMonth() + 1).padStart(2, "0");
        const day = String(base.getDate()).padStart(2, "0");
        return `${year}-${month}-${day}`;
    }

    function parseIsoDateLocal(isoDate) {
        if (!isoDate || typeof isoDate !== "string") {
            return null;
        }
        const match = /^(\d{4})-(\d{2})-(\d{2})$/.exec(isoDate.trim());
        if (!match) {
            return null;
        }
        const year = Number(match[1]);
        const month = Number(match[2]);
        const day = Number(match[3]);
        const date = new Date(year, month - 1, day);
        if (
            date.getFullYear() !== year
            || date.getMonth() !== month - 1
            || date.getDate() !== day
        ) {
            return null;
        }
        return date;
    }

    function formatDate(isoDate) {
        if (!isoDate) {
            return "—";
        }
        const date = parseIsoDateLocal(isoDate);
        if (!date) {
            return escapeHtml(isoDate);
        }
        return date.toLocaleDateString(undefined, {
            year: "numeric",
            month: "short",
            day: "numeric"
        });
    }

    function calculateInclusiveDays(startDate, endDate) {
        const start = parseIsoDateLocal(startDate);
        const end = parseIsoDateLocal(endDate);
        if (!start || !end) {
            return null;
        }
        const utcStart = Date.UTC(start.getFullYear(), start.getMonth(), start.getDate());
        const utcEnd = Date.UTC(end.getFullYear(), end.getMonth(), end.getDate());
        const diffDays = Math.round((utcEnd - utcStart) / 86400000);
        return diffDays >= 0 ? diffDays + 1 : null;
    }

    function renderApprovedPhaseBadge(startDate, endDate) {
        if (!startDate || !endDate) {
            return "";
        }
        const today = getTodayIsoDate();
        if (endDate < today) {
            return `<span class="sl-badge sl-badge-phase-completed"><i class="bi bi-check2-all"></i>Completed</span>`;
        }
        if (startDate > today) {
            return `<span class="sl-badge sl-badge-phase-upcoming"><i class="bi bi-calendar-event"></i>Upcoming</span>`;
        }
        return `<span class="sl-badge sl-badge-phase-active"><i class="bi bi-play-circle-fill"></i>In Progress</span>`;
    }

    function formatDateTime(isoString) {
        if (!isoString) {
            return "—";
        }
        const date = new Date(isoString);
        if (Number.isNaN(date.getTime())) {
            return escapeHtml(isoString);
        }
        return date.toLocaleString(undefined, {
            year: "numeric",
            month: "short",
            day: "numeric",
            hour: "2-digit",
            minute: "2-digit"
        });
    }

    function renderStatusBadge(status) {
        const map = {
            ACTIVE: { cls: "sl-badge-active", icon: "bi-check-circle-fill", label: "ACTIVE" },
            INACTIVE: { cls: "sl-badge-inactive", icon: "bi-slash-circle", label: "INACTIVE" },
            PENDING: { cls: "sl-badge-pending", icon: "bi-clock-fill", label: "PENDING" },
            APPROVED: { cls: "sl-badge-approved", icon: "bi-check-circle-fill", label: "APPROVED" },
            REJECTED: { cls: "sl-badge-rejected", icon: "bi-x-circle-fill", label: "REJECTED" }
        };
        const cfg = map[status] || {
            cls: "sl-badge-inactive",
            icon: "bi-question-circle",
            label: escapeHtml(status || "UNKNOWN")
        };
        return `<span class="sl-badge ${cfg.cls}"><i class="bi ${cfg.icon}"></i>${cfg.label}</span>`;
    }

    function renderConditionBadge(condition) {
        const classMap = {
            NEW: "sl-badge-condition-new",
            VERY_GOOD: "sl-badge-condition-very-good",
            GOOD: "sl-badge-condition-good",
            FAIR: "sl-badge-condition-fair"
        };
        const cls = classMap[condition] || "sl-badge-inactive";
        return `<span class="sl-badge ${cls}">${escapeHtml(formatCondition(condition))}</span>`;
    }

    function renderRoleBadge(role) {
        if (role === "ORG_ADMIN") {
            return `<span class="sl-badge sl-badge-role-admin"><i class="bi bi-shield-check"></i>ORG_ADMIN</span>`;
        }
        return `<span class="sl-badge sl-badge-role-member"><i class="bi bi-person"></i>MEMBER</span>`;
    }

    function ensureConfirmModal() {
        let modalEl = document.getElementById(CONFIRM_MODAL_ID);
        if (modalEl) {
            return modalEl;
        }
        modalEl = document.createElement("div");
        modalEl.id = CONFIRM_MODAL_ID;
        modalEl.className = "modal fade";
        modalEl.tabIndex = -1;
        modalEl.setAttribute("aria-hidden", "true");
        modalEl.innerHTML = `
            <div class="modal-dialog modal-dialog-centered">
                <div class="modal-content border-0 shadow-lg rounded-4">
                    <div class="modal-header border-bottom-0 pb-0">
                        <div class="d-flex align-items-center gap-2">
                            <span id="${CONFIRM_MODAL_ID}-icon" class="sl-stat-icon sl-stat-icon-warning" style="width:2.25rem;height:2.25rem;font-size:1.05rem;"></span>
                            <h5 class="modal-title fw-bold mb-0" id="${CONFIRM_MODAL_ID}-title">Confirm Action</h5>
                        </div>
                        <button type="button" class="btn-close" data-bs-dismiss="modal" aria-label="Close"></button>
                    </div>
                    <div class="modal-body pt-3 text-secondary" id="${CONFIRM_MODAL_ID}-body"></div>
                    <div class="modal-footer border-top-0 pt-0">
                        <button type="button" class="btn btn-outline-secondary" data-bs-dismiss="modal">Cancel</button>
                        <button type="button" class="btn btn-danger px-3" id="${CONFIRM_MODAL_ID}-confirm">Confirm</button>
                    </div>
                </div>
            </div>
        `;
        document.body.appendChild(modalEl);
        return modalEl;
    }

    function confirmAction({
        title = "Confirm Action",
        message = "Are you sure you want to proceed?",
        confirmText = "Confirm",
        confirmVariant = "danger"
    } = {}) {
        const modalEl = ensureConfirmModal();
        const titleEl = document.getElementById(`${CONFIRM_MODAL_ID}-title`);
        const bodyEl = document.getElementById(`${CONFIRM_MODAL_ID}-body`);
        const iconEl = document.getElementById(`${CONFIRM_MODAL_ID}-icon`);
        const confirmBtn = document.getElementById(`${CONFIRM_MODAL_ID}-confirm`);

        titleEl.textContent = title;
        bodyEl.textContent = message;
        confirmBtn.textContent = confirmText;
        confirmBtn.className = `btn btn-${confirmVariant} px-3`;

        if (iconEl) {
            if (confirmVariant === "success") {
                iconEl.className = "sl-stat-icon sl-stat-icon-success";
                iconEl.innerHTML = `<i class="bi bi-check-circle-fill"></i>`;
            } else {
                iconEl.className = "sl-stat-icon sl-stat-icon-warning";
                iconEl.innerHTML = `<i class="bi bi-exclamation-triangle-fill"></i>`;
            }
        }

        const bsModal = global.bootstrap.Modal.getOrCreateInstance(modalEl);

        return new Promise((resolve) => {
            let settled = false;

            const cleanup = () => {
                confirmBtn.removeEventListener("click", onConfirm);
                modalEl.removeEventListener("hidden.bs.modal", onHide);
            };

            const onConfirm = () => {
                settled = true;
                cleanup();
                bsModal.hide();
                resolve(true);
            };

            const onHide = () => {
                if (!settled) {
                    cleanup();
                    resolve(false);
                }
            };

            confirmBtn.addEventListener("click", onConfirm);
            modalEl.addEventListener("hidden.bs.modal", onHide);
            bsModal.show();
        });
    }

    // --- Session & Auth Helpers ---

    function getToken() {
        return global.sessionStorage.getItem(TOKEN_KEY);
    }

    function setSession(loginResponse) {
        if (!loginResponse || !loginResponse.accessToken) {
            throw new Error("Invalid login response: missing accessToken.");
        }
        global.sessionStorage.setItem(TOKEN_KEY, loginResponse.accessToken);
        if (loginResponse.user) {
            setCachedUser(loginResponse.user);
        }
    }

    function getCachedUser() {
        try {
            const raw = global.sessionStorage.getItem(USER_KEY);
            return raw ? JSON.parse(raw) : null;
        } catch {
            return null;
        }
    }

    function setCachedUser(user) {
        if (user) {
            global.sessionStorage.setItem(USER_KEY, JSON.stringify(user));
        }
    }

    function clearSession() {
        global.sessionStorage.removeItem(TOKEN_KEY);
        global.sessionStorage.removeItem(USER_KEY);
    }

    function isOrgAdmin(user) {
        return Boolean(user && user.role === "ORG_ADMIN");
    }

    function logout() {
        clearSession();
        global.location.href = "index.html?reason=logged_out";
    }

    function buildNavLink(href, label, icon, key, activePage) {
        const isActive = key === activePage;
        const activeClass = isActive ? " active" : "";
        const ariaCurrent = isActive ? ' aria-current="page"' : "";
        return `
            <li class="nav-item">
                <a class="nav-link${activeClass}" href="${href}"${ariaCurrent}>
                    <i class="bi ${icon} me-1"></i>${escapeHtml(label)}
                </a>
            </li>
        `;
    }

    function renderNavbar(user, activePage) {
        const container = document.getElementById("navbar-container");
        if (!container) {
            return;
        }

        const admin = isOrgAdmin(user);
        const navLinks = [
            buildNavLink("dashboard.html", "Dashboard", "bi-grid-1x2", "dashboard", activePage),
            buildNavLink("equipment.html", "Catalog", "bi-laptop", "equipment", activePage),
            buildNavLink("equipment-form.html", "Publish", "bi-plus-circle", "equipment-form", activePage),
            buildNavLink("my-reservations.html", "My Reservations", "bi-calendar-check", "my-reservations", activePage)
        ];

        if (admin) {
            navLinks.push(
                buildNavLink("incoming-requests.html", "Incoming", "bi-inbox", "incoming-requests", activePage),
                buildNavLink("users.html", "Users", "bi-people", "users", activePage),
                buildNavLink("organization.html", "Organization", "bi-building", "organization", activePage)
            );
        }

        const initials = escapeHtml(getInitials(user.fullName));

        container.innerHTML = `
            <nav class="navbar navbar-expand-xl navbar-dark sl-navbar sticky-top">
                <div class="container-fluid px-3 px-lg-4">
                    <a class="navbar-brand d-flex align-items-center gap-2 me-xl-3" href="dashboard.html">
                        <span class="sl-brand-mark"><i class="bi bi-share-fill"></i></span>
                        <span>ShareLab</span>
                    </a>
                    <button class="navbar-toggler border-0" type="button" data-bs-toggle="collapse" data-bs-target="#slNavbarMenu"
                            aria-controls="slNavbarMenu" aria-expanded="false" aria-label="Toggle navigation">
                        <span class="navbar-toggler-icon"></span>
                    </button>
                    <div class="collapse navbar-collapse" id="slNavbarMenu">
                        <ul class="navbar-nav me-auto mb-2 mb-xl-0 gap-xl-1">
                            ${navLinks.join("")}
                        </ul>
                        <div class="d-flex flex-column flex-xl-row align-items-xl-center gap-2 pt-2 pt-xl-0 mt-2 mt-xl-0">
                            <div class="sl-nav-user-pill align-self-start align-self-xl-center">
                                <span class="sl-avatar sl-avatar-sm sl-avatar-nav" aria-hidden="true">${initials}</span>
                                <div class="lh-sm pe-1">
                                    <div class="text-white fw-semibold small d-flex align-items-center gap-2">
                                        <span>${escapeHtml(user.fullName)}</span>
                                        ${renderRoleBadge(user.role)}
                                    </div>
                                    <div class="text-white-50" style="font-size: 0.74rem;">${escapeHtml(user.organizationName)}</div>
                                </div>
                            </div>
                            <button type="button" class="btn btn-outline-light btn-sm align-self-start align-self-xl-center" id="sl-logout-btn" title="Sign out">
                                <i class="bi bi-box-arrow-right me-1"></i>Logout
                            </button>
                        </div>
                    </div>
                </div>
            </nav>
        `;

        const logoutBtn = document.getElementById("sl-logout-btn");
        if (logoutBtn) {
            logoutBtn.addEventListener("click", logout);
        }
    }

    /**
     * Guards a protected page by validating the JWT with GET /api/auth/me.
     * Backend verifies signature, expiry, user.isActive, and organization.isActive.
     */
    async function requireAuth({ activePage = "", requireOrgAdmin = false } = {}) {
        if (!getToken()) {
            global.location.href = "index.html";
            return null;
        }

        let user;
        try {
            user = await global.ShareLabApi.getCurrentUser();
        } catch (error) {
            if (error.status === 401 || error.status === 403) {
                clearSession();
                global.location.href = "index.html?reason=session_expired";
                return null;
            }
            const alertContainer = document.getElementById("page-alert");
            if (alertContainer) {
                showAlert(alertContainer, error.message || "Failed to verify session with server.", "danger");
            }
            return null;
        }

        setCachedUser(user);
        renderNavbar(user, activePage);

        if (requireOrgAdmin && !isOrgAdmin(user)) {
            return { user, authorized: false };
        }

        return { user, authorized: true };
    }

    global.ShareLabAuth = {
        TOKEN_KEY,
        USER_KEY,
        getToken,
        setSession,
        getCachedUser,
        setCachedUser,
        clearSession,
        isOrgAdmin,
        logout,
        renderNavbar,
        requireAuth
    };

    global.ShareLabUI = {
        escapeHtml,
        getInitials,
        renderAvatar,
        getCategoryMeta,
        renderCategoryIcon,
        renderCategoryPill,
        showAlert,
        clearAlert,
        setFlashMessage,
        consumeFlashMessage,
        formatCondition,
        formatOrgType,
        getTodayIsoDate,
        addDaysIsoDate,
        formatDate,
        calculateInclusiveDays,
        renderApprovedPhaseBadge,
        formatDateTime,
        renderStatusBadge,
        renderConditionBadge,
        renderRoleBadge,
        confirmAction
    };
})(window);
