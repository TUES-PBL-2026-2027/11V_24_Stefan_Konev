/**
 * ShareLab User Management Controller (ORG_ADMIN only)
 * Lists organization accounts, creates new MEMBER users, and deactivates/reactivates own-org MEMBERs.
 */
(function () {
    "use strict";

    const EMAIL_REGEX = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;

    const alertContainer = document.getElementById("page-alert");
    const blockedEl = document.getElementById("access-blocked");
    const pageContentEl = document.getElementById("page-content");
    const subtitleEl = document.getElementById("users-subtitle");
    const memberOrgLabel = document.getElementById("member-org-label");
    const refreshBtn = document.getElementById("refresh-btn");
    const userSearchInput = document.getElementById("user-search");
    const resultsCountEl = document.getElementById("results-count");
    const loadingEl = document.getElementById("users-loading");
    const resultsEl = document.getElementById("users-results");
    const tabButtons = document.querySelectorAll("#user-status-tabs [data-status]");

    const createAlertEl = document.getElementById("create-user-alert");
    const createForm = document.getElementById("create-member-form");
    const fullNameInput = document.getElementById("member-full-name");
    const emailInput = document.getElementById("member-email");
    const passwordInput = document.getElementById("member-password");
    const pwMeterBar = document.getElementById("pw-meter-bar");
    const pwLengthLabel = document.getElementById("pw-length-label");
    const togglePasswordBtn = document.getElementById("toggle-password-btn");
    const togglePasswordIcon = document.getElementById("toggle-password-icon");
    const createBtn = document.getElementById("create-member-btn");
    const createSpinner = document.getElementById("create-member-spinner");
    const createText = document.getElementById("create-member-text");

    const fieldInputs = {
        fullName: fullNameInput,
        email: emailInput,
        password: passwordInput
    };
    const fieldErrorEls = {
        fullName: document.getElementById("err-fullName"),
        email: document.getElementById("err-email"),
        password: document.getElementById("err-password")
    };

    let currentUser = null;
    let allUsers = [];
    let activeFilter = "ALL";
    let statusChangeInFlight = false;

    function updateCounts() {
        const counts = {
            ALL: allUsers.length,
            ACTIVE: allUsers.filter((u) => u.active).length,
            INACTIVE: allUsers.filter((u) => !u.active).length
        };
        Object.entries(counts).forEach(([key, value]) => {
            const el = document.getElementById(`count-${key}`);
            if (el) {
                el.textContent = String(value);
            }
        });
    }

    function updatePasswordMeter() {
        if (!pwMeterBar || !pwLengthLabel) {
            return;
        }
        const len = passwordInput.value.length;
        pwLengthLabel.textContent = `${len} ${len === 1 ? "char" : "chars"}`;
        if (len === 0) {
            pwMeterBar.style.width = "0%";
            pwMeterBar.style.backgroundColor = "transparent";
        } else if (len < 8 || len > 72) {
            pwMeterBar.style.width = `${Math.min(100, Math.round((len / 8) * 50))}%`;
            pwMeterBar.style.backgroundColor = "#ef4444";
        } else if (len < 12) {
            pwMeterBar.style.width = "68%";
            pwMeterBar.style.backgroundColor = "#f59e0b";
        } else {
            pwMeterBar.style.width = "100%";
            pwMeterBar.style.backgroundColor = "#10b981";
        }
    }

    function renderActionCell(user) {
        const isSelf = currentUser && user.id === currentUser.id;
        if (isSelf || user.role === "ORG_ADMIN") {
            return `<span class="small text-muted"><i class="bi bi-lock me-1"></i>Protected</span>`;
        }

        if (user.active) {
            return `
                <button
                    type="button"
                    class="btn btn-sm btn-outline-danger"
                    data-action="deactivate"
                    data-id="${ShareLabUI.escapeHtml(user.id)}"
                >
                    <i class="bi bi-person-slash me-1"></i>Deactivate
                </button>
            `;
        }

        return `
            <button
                type="button"
                class="btn btn-sm btn-outline-success"
                data-action="reactivate"
                data-id="${ShareLabUI.escapeHtml(user.id)}"
            >
                <i class="bi bi-person-check me-1"></i>Reactivate
            </button>
        `;
    }

    function renderUsers() {
        const query = userSearchInput ? userSearchInput.value.trim().toLowerCase() : "";
        const filtered = allUsers.filter((u) => {
            if (activeFilter === "ACTIVE" && !u.active) {
                return false;
            }
            if (activeFilter === "INACTIVE" && u.active) {
                return false;
            }
            if (query) {
                const haystack = `${u.fullName || ""} ${u.email || ""}`.toLowerCase();
                return haystack.includes(query);
            }
            return true;
        });

        const label = filtered.length === 1 ? "account" : "accounts";
        resultsCountEl.textContent = activeFilter === "ALL"
            ? `${filtered.length} ${label} shown`
            : `${filtered.length} ${activeFilter.toLowerCase()} ${label}`;

        if (filtered.length === 0) {
            resultsEl.innerHTML = `
                <div class="sl-empty-state">
                    <i class="bi bi-people"></i>
                    <p class="fw-semibold mb-1">No matching accounts</p>
                    <p class="small mb-0">Try clearing the search input or selecting another status filter.</p>
                </div>
            `;
            return;
        }

        const sorted = [...filtered].sort((a, b) => {
            if (a.role !== b.role) {
                return a.role === "ORG_ADMIN" ? -1 : 1;
            }
            return (a.fullName || "").localeCompare(b.fullName || "");
        });

        const rows = sorted.map((user) => {
            const isSelf = currentUser && user.id === currentUser.id;
            const youBadge = isSelf
                ? `<span class="sl-badge sl-badge-own-org ms-1">You</span>`
                : "";
            const statusKey = user.active ? "ACTIVE" : "INACTIVE";

            return `
                <tr>
                    <td class="ps-3 ps-md-4">
                        <div class="d-flex align-items-center gap-3">
                            ${ShareLabUI.renderAvatar(user.fullName)}
                            <div>
                                <div class="fw-semibold text-dark">
                                    ${ShareLabUI.escapeHtml(user.fullName)}${youBadge}
                                </div>
                                <div class="small text-muted">${ShareLabUI.escapeHtml(user.email)}</div>
                            </div>
                        </div>
                    </td>
                    <td>${ShareLabUI.renderRoleBadge(user.role)}</td>
                    <td>${ShareLabUI.renderStatusBadge(statusKey)}</td>
                    <td class="text-nowrap small text-muted">${ShareLabUI.formatDateTime(user.createdAt)}</td>
                    <td class="text-end pe-3 pe-md-4">${renderActionCell(user)}</td>
                </tr>
            `;
        }).join("");

        resultsEl.innerHTML = `
            <div class="table-responsive">
                <table class="table sl-table table-hover mb-0">
                    <thead>
                        <tr>
                            <th class="ps-3 ps-md-4">User</th>
                            <th>Role</th>
                            <th>Status</th>
                            <th>Created</th>
                            <th class="text-end pe-3 pe-md-4">Action</th>
                        </tr>
                    </thead>
                    <tbody>${rows}</tbody>
                </table>
            </div>
        `;
    }

    function setActiveTab(status) {
        activeFilter = status;
        tabButtons.forEach((btn) => {
            const isSelected = btn.getAttribute("data-status") === status;
            btn.classList.toggle("active", isSelected);
            btn.setAttribute("aria-selected", String(isSelected));
        });
        renderUsers();
    }

    async function loadUsers({ preserveAlert = false } = {}) {
        loadingEl.classList.remove("d-none");
        resultsEl.classList.add("d-none");
        refreshBtn.disabled = true;
        if (!preserveAlert) {
            ShareLabUI.clearAlert(alertContainer);
        }

        try {
            allUsers = await ShareLabApi.getUsers() || [];
            updateCounts();
            renderUsers();
            loadingEl.classList.add("d-none");
            resultsEl.classList.remove("d-none");
        } catch (error) {
            loadingEl.classList.add("d-none");
            resultsCountEl.textContent = "Failed to load users";
            ShareLabUI.showAlert(
                alertContainer,
                error.message || "Unable to load organization accounts.",
                "danger"
            );
        } finally {
            refreshBtn.disabled = false;
        }
    }

    async function handleUserStatusAction(action, id) {
        if (statusChangeInFlight) {
            return;
        }
        const target = allUsers.find((u) => String(u.id) === String(id));
        if (!target || target.id === currentUser.id || target.role === "ORG_ADMIN") {
            return;
        }

        const isDeactivate = action === "deactivate";
        const confirmed = await ShareLabUI.confirmAction({
            title: isDeactivate ? "Deactivate Member Account" : "Reactivate Member Account",
            message: isDeactivate
                ? `Deactivate "${target.fullName}" (${target.email})? They will immediately lose access to ShareLab and cannot log in or submit new reservations until reactivated.`
                : `Reactivate "${target.fullName}" (${target.email})? They will regain access to ShareLab as a MEMBER of your organization.`,
            confirmText: isDeactivate ? "Deactivate" : "Reactivate",
            confirmVariant: isDeactivate ? "danger" : "success"
        });

        if (!confirmed) {
            return;
        }

        statusChangeInFlight = true;
        ShareLabUI.clearAlert(alertContainer);

        try {
            if (isDeactivate) {
                await ShareLabApi.deactivateUser(target.id);
                ShareLabUI.showAlert(
                    alertContainer,
                    `Member account "${target.fullName}" has been deactivated.`,
                    "success"
                );
            } else {
                await ShareLabApi.reactivateUser(target.id);
                ShareLabUI.showAlert(
                    alertContainer,
                    `Member account "${target.fullName}" has been reactivated.`,
                    "success"
                );
            }
            await loadUsers({ preserveAlert: true });
        } catch (error) {
            ShareLabUI.showAlert(
                alertContainer,
                error.message || `Failed to ${action} user account.`,
                "danger"
            );
        } finally {
            statusChangeInFlight = false;
        }
    }

    function clearFormValidation() {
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

    function setCreating(isCreating) {
        createBtn.disabled = isCreating;
        createSpinner.classList.toggle("d-none", !isCreating);
        createText.innerHTML = isCreating
            ? "Creating Account..."
            : `<i class="bi bi-person-plus me-1"></i>Create Member Account`;
    }

    async function handleCreateMember(event) {
        event.preventDefault();
        clearFormValidation();
        ShareLabUI.clearAlert(createAlertEl);

        const fullName = fullNameInput.value.trim();
        const email = emailInput.value.trim();
        const password = passwordInput.value;

        let valid = true;
        if (!fullName) {
            setFieldError("fullName", "Full name must not be blank.");
            valid = false;
        } else if (fullName.length > 150) {
            setFieldError("fullName", "Full name must not exceed 150 characters.");
            valid = false;
        }

        if (!email) {
            setFieldError("email", "Email must not be blank.");
            valid = false;
        } else if (!EMAIL_REGEX.test(email)) {
            setFieldError("email", "Email must be a valid email address.");
            valid = false;
        } else if (email.length > 150) {
            setFieldError("email", "Email must not exceed 150 characters.");
            valid = false;
        }

        if (!password || password.trim() === "") {
            setFieldError("password", "Password must not be blank.");
            valid = false;
        } else if (password.length < 8 || password.length > 72) {
            setFieldError("password", "Password must be between 8 and 72 characters.");
            valid = false;
        }

        if (!valid) {
            ShareLabUI.showAlert(createAlertEl, "Please correct the highlighted fields and try again.", "danger");
            return;
        }

        setCreating(true);
        try {
            const created = await ShareLabApi.createMember({
                fullName,
                email,
                password
            });

            createForm.reset();
            passwordInput.type = "password";
            togglePasswordIcon.className = "bi bi-eye";
            updatePasswordMeter();

            ShareLabUI.showAlert(
                createAlertEl,
                `Created MEMBER account for "${created.fullName}" (${created.email}).`,
                "success"
            );
            await loadUsers({ preserveAlert: true });
        } catch (error) {
            if (error.fieldErrors && typeof error.fieldErrors === "object") {
                Object.entries(error.fieldErrors).forEach(([field, msg]) => {
                    setFieldError(field, msg);
                });
            }
            const alertType = error.status === 409 ? "warning" : "danger";
            ShareLabUI.showAlert(
                createAlertEl,
                error.message || "Unable to create member account.",
                alertType,
                error.fieldErrors
            );
        } finally {
            setCreating(false);
        }
    }

    async function init() {
        const authResult = await ShareLabAuth.requireAuth({
            activePage: "users",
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
        subtitleEl.innerHTML = `Manage accounts for <strong>${ShareLabUI.escapeHtml(currentUser.organizationName)}</strong> and provision new <code>MEMBER</code> users.`;
        memberOrgLabel.textContent = currentUser.organizationName;
        pageContentEl.classList.remove("d-none");

        tabButtons.forEach((btn) => {
            btn.addEventListener("click", () => {
                setActiveTab(btn.getAttribute("data-status"));
            });
        });

        if (userSearchInput) {
            userSearchInput.addEventListener("input", renderUsers);
        }

        passwordInput.addEventListener("input", updatePasswordMeter);

        resultsEl.addEventListener("click", (event) => {
            const btn = event.target.closest("button[data-action][data-id]");
            if (!btn || btn.disabled) {
                return;
            }
            handleUserStatusAction(btn.getAttribute("data-action"), btn.getAttribute("data-id"));
        });

        togglePasswordBtn.addEventListener("click", () => {
            const show = passwordInput.type === "password";
            passwordInput.type = show ? "text" : "password";
            togglePasswordIcon.className = show ? "bi bi-eye-slash" : "bi bi-eye";
        });

        createForm.addEventListener("submit", handleCreateMember);
        refreshBtn.addEventListener("click", () => loadUsers());

        await loadUsers();
    }

    document.addEventListener("DOMContentLoaded", init);
})();
