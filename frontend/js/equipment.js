/**
 * ShareLab Equipment Catalog & Own-Organization Equipment Controller
 */
(function () {
    "use strict";

    const alertContainer = document.getElementById("page-alert");
    const subtitleEl = document.getElementById("equipment-subtitle");
    const tabsEl = document.getElementById("equipment-tabs");
    const tabCatalogBtn = document.getElementById("tab-catalog");
    const tabMineBtn = document.getElementById("tab-mine");
    const filterCard = document.getElementById("filter-card");
    const filterForm = document.getElementById("filter-form");
    const filterNameInput = document.getElementById("filter-name");
    const filterCategorySelect = document.getElementById("filter-category");
    const filterOrgGroup = document.getElementById("filter-org-group");
    const filterOrgSelect = document.getElementById("filter-organization");
    const filterStatusGroup = document.getElementById("filter-status-group");
    const filterStatusSelect = document.getElementById("filter-status");
    const resetBtn = document.getElementById("reset-filters-btn");
    const resultsCountEl = document.getElementById("results-count");
    const resultsHintEl = document.getElementById("results-hint");
    const loadingEl = document.getElementById("equipment-loading");
    const resultsEl = document.getElementById("equipment-results");

    let currentUser = null;
    let currentView = "catalog"; // "catalog" | "mine"
    let cachedOwnEquipment = null;

    function setLoading(isLoading) {
        loadingEl.classList.toggle("d-none", !isLoading);
        resultsEl.classList.toggle("d-none", isLoading);
    }

    function populateCategories(categories) {
        const options = categories.map(
            (cat) => `<option value="${ShareLabUI.escapeHtml(cat.id)}">${ShareLabUI.escapeHtml(cat.name)}</option>`
        );
        filterCategorySelect.innerHTML = `<option value="">All Categories</option>${options.join("")}`;
    }

    function populateOrganizations(organizations) {
        const options = organizations.map(
            (org) => `<option value="${ShareLabUI.escapeHtml(org.id)}">${ShareLabUI.escapeHtml(org.name)}</option>`
        );
        filterOrgSelect.innerHTML = `<option value="">All Active Institutions</option>${options.join("")}`;
    }

    function updateViewTabsUI() {
        const isMine = currentView === "mine";
        tabCatalogBtn.classList.toggle("active", !isMine);
        tabCatalogBtn.setAttribute("aria-selected", String(!isMine));
        tabMineBtn.classList.toggle("active", isMine);
        tabMineBtn.setAttribute("aria-selected", String(isMine));

        filterOrgGroup.classList.toggle("d-none", isMine);
        filterStatusGroup.classList.toggle("d-none", !isMine);

        if (isMine) {
            filterCard.style.borderTopLeftRadius = "0";
            subtitleEl.textContent = "Manage all physical equipment belonging to your organization, including inactive devices.";
            resultsHintEl.textContent = "Showing your organization's full inventory";
        } else {
            if (ShareLabAuth.isOrgAdmin(currentUser)) {
                filterCard.style.borderTopLeftRadius = "0";
            }
            subtitleEl.textContent = "Search and filter active physical equipment across active educational institutions.";
            resultsHintEl.textContent = "Only ACTIVE equipment from active institutions is listed";
        }
    }

    function renderEquipmentList(items) {
        const count = items.length;
        resultsCountEl.textContent = count === 1 ? "1 device found" : `${count} devices found`;

        if (count === 0) {
            const emptyTitle = currentView === "mine"
                ? "No matching devices in your organization"
                : "No active equipment matched your filters";
            const emptyDesc = currentView === "mine"
                ? "Try adjusting your filters or publish a new physical device."
                : "Try broadening your search terms or clearing the active filters.";

            resultsEl.innerHTML = `
                <div class="sl-empty-state">
                    <i class="bi bi-search"></i>
                    <p class="fw-semibold mb-1">${ShareLabUI.escapeHtml(emptyTitle)}</p>
                    <p class="small mb-3">${ShareLabUI.escapeHtml(emptyDesc)}</p>
                    <button type="button" class="btn btn-sm btn-outline-secondary" id="empty-reset-btn">
                        Reset Filters
                    </button>
                </div>
            `;
            const emptyResetBtn = document.getElementById("empty-reset-btn");
            if (emptyResetBtn) {
                emptyResetBtn.addEventListener("click", resetFilters);
            }
            return;
        }

        const admin = ShareLabAuth.isOrgAdmin(currentUser);
        const rows = items.map((item) => {
            const isOwnOrg = item.organizationId === currentUser.organizationId;
            const canEdit = admin && isOwnOrg;
            const ownBadge = isOwnOrg
                ? `<span class="sl-badge sl-badge-own-org ms-1">Your Org</span>`
                : "";
            const modelText = item.model
                ? ShareLabUI.escapeHtml(item.model)
                : `<span class="text-muted">Model not specified</span>`;
            const editBtn = canEdit
                ? `<a href="equipment-form.html?id=${encodeURIComponent(item.id)}" class="btn btn-sm btn-outline-primary">
                        <i class="bi bi-pencil me-1"></i>Edit
                   </a>`
                : "";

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
                        <span>${ShareLabUI.escapeHtml(item.organizationName)}</span>
                        ${ownBadge}
                    </td>
                    <td>${ShareLabUI.renderConditionBadge(item.condition)}</td>
                    <td>${ShareLabUI.renderStatusBadge(item.status)}</td>
                    <td class="text-end pe-3 pe-md-4 text-nowrap">
                        <div class="d-inline-flex gap-1">
                            <a href="equipment-detail.html?id=${encodeURIComponent(item.id)}" class="btn btn-sm btn-outline-secondary">
                                View Details
                            </a>
                            ${editBtn}
                        </div>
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
                            <th>Category</th>
                            <th>Institution</th>
                            <th>Condition</th>
                            <th>Status</th>
                            <th class="text-end pe-3 pe-md-4">Actions</th>
                        </tr>
                    </thead>
                    <tbody>${rows}</tbody>
                </table>
            </div>
        `;
    }

    function applyClientSideOwnFilters(items) {
        const nameTerm = filterNameInput.value.trim().toLowerCase();
        const categoryId = filterCategorySelect.value;
        const status = filterStatusSelect.value;

        return items.filter((item) => {
            if (nameTerm && !item.name.toLowerCase().includes(nameTerm)) {
                return false;
            }
            if (categoryId && String(item.categoryId) !== categoryId) {
                return false;
            }
            if (status && item.status !== status) {
                return false;
            }
            return true;
        });
    }

    async function loadResults({ forceReloadMine = false } = {}) {
        ShareLabUI.clearAlert(alertContainer);
        setLoading(true);
        try {
            if (currentView === "mine") {
                if (forceReloadMine || cachedOwnEquipment === null) {
                    cachedOwnEquipment = await ShareLabApi.getMyOrgEquipment();
                }
                const filtered = applyClientSideOwnFilters(cachedOwnEquipment || []);
                renderEquipmentList(filtered);
            } else {
                const items = await ShareLabApi.searchEquipment({
                    name: filterNameInput.value,
                    categoryId: filterCategorySelect.value,
                    organizationId: filterOrgSelect.value
                });
                renderEquipmentList(items || []);
            }
        } catch (error) {
            resultsCountEl.textContent = "Unable to load equipment";
            resultsEl.innerHTML = `
                <div class="sl-empty-state">
                    <i class="bi bi-exclamation-triangle"></i>
                    <p class="fw-semibold mb-0">Failed to fetch equipment list.</p>
                </div>
            `;
            ShareLabUI.showAlert(
                alertContainer,
                error.message || "Unable to fetch equipment from the server.",
                "danger"
            );
        } finally {
            setLoading(false);
        }
    }

    function resetFilters() {
        filterNameInput.value = "";
        filterCategorySelect.value = "";
        filterOrgSelect.value = "";
        filterStatusSelect.value = "";
        loadResults();
    }

    function switchView(view) {
        if (currentView === view) {
            return;
        }
        currentView = view;
        const url = new URL(window.location.href);
        if (view === "mine") {
            url.searchParams.set("view", "mine");
        } else {
            url.searchParams.delete("view");
        }
        window.history.replaceState({}, "", url.toString());
        updateViewTabsUI();
        loadResults({ forceReloadMine: view === "mine" });
    }

    function bindEvents() {
        filterForm.addEventListener("submit", (event) => {
            event.preventDefault();
            loadResults();
        });

        filterCategorySelect.addEventListener("change", () => loadResults());
        filterOrgSelect.addEventListener("change", () => loadResults());
        filterStatusSelect.addEventListener("change", () => loadResults());
        resetBtn.addEventListener("click", resetFilters);

        tabCatalogBtn.addEventListener("click", () => switchView("catalog"));
        tabMineBtn.addEventListener("click", () => switchView("mine"));
    }

    async function init() {
        const authResult = await ShareLabAuth.requireAuth({ activePage: "equipment" });
        if (!authResult) {
            return;
        }
        currentUser = authResult.user;
        ShareLabUI.consumeFlashMessage(alertContainer);

        const admin = ShareLabAuth.isOrgAdmin(currentUser);
        if (admin) {
            tabsEl.classList.remove("d-none");
            const params = new URLSearchParams(window.location.search);
            if (params.get("view") === "mine") {
                currentView = "mine";
            }
        }

        updateViewTabsUI();
        bindEvents();

        try {
            const [categories, organizations] = await Promise.all([
                ShareLabApi.getCategories(),
                ShareLabApi.getOrganizations()
            ]);
            populateCategories(categories || []);
            populateOrganizations(organizations || []);
        } catch (error) {
            ShareLabUI.showAlert(
                alertContainer,
                error.message || "Unable to load filter options.",
                "warning"
            );
        }

        await loadResults({ forceReloadMine: currentView === "mine" });
    }

    document.addEventListener("DOMContentLoaded", init);
})();
