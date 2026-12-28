/**
 * ShareLab Equipment Catalog & Own-Organization Equipment Controller
 * Supports combinable search filters, debounced live search, active filter chips, and Card/Table layout modes.
 */
(function () {
    "use strict";

    const LAYOUT_STORAGE_KEY = "sharelab_equipment_layout";

    const alertContainer = document.getElementById("page-alert");
    const subtitleEl = document.getElementById("equipment-subtitle");
    const tabsEl = document.getElementById("equipment-tabs");
    const tabCatalogBtn = document.getElementById("tab-catalog");
    const tabMineBtn = document.getElementById("tab-mine");
    const filterForm = document.getElementById("filter-form");
    const filterNameInput = document.getElementById("filter-name");
    const filterCategorySelect = document.getElementById("filter-category");
    const filterOrgGroup = document.getElementById("filter-org-group");
    const filterOrgSelect = document.getElementById("filter-organization");
    const filterStatusGroup = document.getElementById("filter-status-group");
    const filterStatusSelect = document.getElementById("filter-status");
    const resetBtn = document.getElementById("reset-filters-btn");
    const activeFiltersBar = document.getElementById("active-filters-bar");
    const resultsCountEl = document.getElementById("results-count");
    const resultsHintEl = document.getElementById("results-hint");
    const layoutGridBtn = document.getElementById("layout-grid-btn");
    const layoutTableBtn = document.getElementById("layout-table-btn");
    const loadingEl = document.getElementById("equipment-loading");
    const resultsEl = document.getElementById("equipment-results");

    let currentUser = null;
    let currentView = "catalog"; // "catalog" | "mine"
    let currentLayout = window.sessionStorage.getItem(LAYOUT_STORAGE_KEY) === "table" ? "table" : "grid";
    let cachedOwnEquipment = null;
    let lastRenderedItems = [];
    let debounceTimer = null;

    function setLoading(isLoading) {
        loadingEl.classList.toggle("d-none", !isLoading);
        resultsEl.classList.toggle("d-none", isLoading);
    }

    function updateLayoutButtonsUI() {
        const isGrid = currentLayout === "grid";
        layoutGridBtn.classList.toggle("active", isGrid);
        layoutTableBtn.classList.toggle("active", !isGrid);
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
            subtitleEl.textContent = "Manage all physical equipment belonging to your organization, including inactive devices.";
            resultsHintEl.textContent = "• Showing your organization's full inventory";
        } else {
            subtitleEl.textContent = "Search and filter active physical equipment across active educational institutions.";
            resultsHintEl.textContent = "• ACTIVE equipment from active institutions";
        }
    }

    function renderActiveFilterChips() {
        if (!activeFiltersBar) {
            return;
        }
        const chips = [];
        const nameVal = filterNameInput.value.trim();
        const catVal = filterCategorySelect.value;
        const orgVal = currentView === "catalog" ? filterOrgSelect.value : "";
        const statusVal = currentView === "mine" ? filterStatusSelect.value : "";

        if (nameVal) {
            chips.push({ key: "name", label: `Name: "${nameVal}"` });
        }
        if (catVal) {
            const catText = filterCategorySelect.options[filterCategorySelect.selectedIndex]?.text || catVal;
            chips.push({ key: "category", label: `Category: ${catText}` });
        }
        if (orgVal) {
            const orgText = filterOrgSelect.options[filterOrgSelect.selectedIndex]?.text || orgVal;
            chips.push({ key: "organization", label: `Institution: ${orgText}` });
        }
        if (statusVal) {
            chips.push({ key: "status", label: `Status: ${statusVal}` });
        }

        if (chips.length === 0) {
            activeFiltersBar.classList.add("d-none");
            activeFiltersBar.classList.remove("d-flex");
            activeFiltersBar.innerHTML = "";
            return;
        }

        const chipsHtml = chips.map((c) => `
            <span class="sl-chip">
                <span>${ShareLabUI.escapeHtml(c.label)}</span>
                <button type="button" class="sl-chip-remove" data-clear-filter="${c.key}" aria-label="Remove filter">
                    <i class="bi bi-x-circle-fill"></i>
                </button>
            </span>
        `).join("");

        activeFiltersBar.innerHTML = `
            <span class="small text-muted fw-semibold me-1">Active filters:</span>
            ${chipsHtml}
        `;
        activeFiltersBar.classList.remove("d-none");
        activeFiltersBar.classList.add("d-flex");
    }

    function renderGridCards(items) {
        const admin = ShareLabAuth.isOrgAdmin(currentUser);
        const cards = items.map((item) => {
            const isOwnOrg = item.organizationId === currentUser.organizationId;
            const canEdit = admin && isOwnOrg;
            const ownBadge = isOwnOrg
                ? `<span class="sl-badge sl-badge-own-org">Your Org</span>`
                : "";
            const modelText = item.model
                ? ShareLabUI.escapeHtml(item.model)
                : "Model not specified";
            const actionLabel = (!isOwnOrg && item.status === "ACTIVE") ? "View & Reserve" : "View Details";
            const editBtn = canEdit
                ? `<a href="equipment-form.html?id=${encodeURIComponent(item.id)}" class="btn btn-sm btn-outline-primary" title="Edit device">
                        <i class="bi bi-pencil"></i>
                   </a>`
                : "";

            return `
                <div class="col-12 col-md-6 col-xl-4">
                    <article class="sl-card sl-card-hover sl-eq-card">
                        <div class="d-flex align-items-start justify-content-between gap-2 mb-3">
                            <div class="d-flex align-items-center gap-2">
                                ${ShareLabUI.renderCategoryIcon(item.categoryName)}
                                ${ShareLabUI.renderCategoryPill(item.categoryName)}
                            </div>
                            <div class="d-flex flex-wrap justify-content-end gap-1">
                                ${ShareLabUI.renderConditionBadge(item.condition)}
                                ${currentView === "mine" || item.status === "INACTIVE" ? ShareLabUI.renderStatusBadge(item.status) : ""}
                            </div>
                        </div>

                        <a href="equipment-detail.html?id=${encodeURIComponent(item.id)}" class="sl-eq-card-title mb-1">
                            ${ShareLabUI.escapeHtml(item.name)}
                        </a>
                        <div class="small text-muted mb-2">${modelText}</div>
                        <p class="sl-eq-card-desc mb-3">${ShareLabUI.escapeHtml(item.description)}</p>

                        <div class="sl-eq-card-footer d-flex align-items-center justify-content-between gap-2">
                            <div class="min-w-0">
                                <div class="small fw-semibold text-dark text-truncate">
                                    <i class="bi bi-building text-muted me-1"></i>${ShareLabUI.escapeHtml(item.organizationName)}
                                </div>
                                <div class="d-flex align-items-center gap-1 mt-1">
                                    <span class="small text-muted">${ShareLabUI.escapeHtml(ShareLabUI.formatOrgType(item.organizationType))}</span>
                                    ${ownBadge}
                                </div>
                            </div>
                            <div class="d-flex align-items-center gap-1 flex-shrink-0">
                                <a href="equipment-detail.html?id=${encodeURIComponent(item.id)}" class="btn btn-sm ${!isOwnOrg && item.status === "ACTIVE" ? "btn-sl-primary" : "btn-outline-secondary"}">
                                    ${actionLabel}
                                </a>
                                ${editBtn}
                            </div>
                        </div>
                    </article>
                </div>
            `;
        }).join("");

        return `<div class="p-3 p-md-4"><div class="row g-3">${cards}</div></div>`;
    }

    function renderTableRows(items) {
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
                        <span class="fw-medium">${ShareLabUI.escapeHtml(item.organizationName)}</span>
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

        return `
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

    function renderEquipmentList(items) {
        lastRenderedItems = items;
        renderActiveFilterChips();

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

        resultsEl.innerHTML = currentLayout === "grid"
            ? renderGridCards(items)
            : renderTableRows(items);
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
        if (debounceTimer) {
            clearTimeout(debounceTimer);
        }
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

    function switchLayout(layout) {
        if (currentLayout === layout) {
            return;
        }
        currentLayout = layout;
        try {
            window.sessionStorage.setItem(LAYOUT_STORAGE_KEY, layout);
        } catch {
            // Ignore storage errors
        }
        updateLayoutButtonsUI();
        renderEquipmentList(lastRenderedItems);
    }

    function bindEvents() {
        filterForm.addEventListener("submit", (event) => {
            event.preventDefault();
            if (debounceTimer) {
                clearTimeout(debounceTimer);
            }
            loadResults();
        });

        filterNameInput.addEventListener("input", () => {
            if (debounceTimer) {
                clearTimeout(debounceTimer);
            }
            debounceTimer = setTimeout(() => {
                loadResults();
            }, 280);
        });

        filterCategorySelect.addEventListener("change", () => loadResults());
        filterOrgSelect.addEventListener("change", () => loadResults());
        filterStatusSelect.addEventListener("change", () => loadResults());
        resetBtn.addEventListener("click", resetFilters);

        if (activeFiltersBar) {
            activeFiltersBar.addEventListener("click", (event) => {
                const btn = event.target.closest("[data-clear-filter]");
                if (!btn) {
                    return;
                }
                const key = btn.getAttribute("data-clear-filter");
                if (key === "name") {
                    filterNameInput.value = "";
                } else if (key === "category") {
                    filterCategorySelect.value = "";
                } else if (key === "organization") {
                    filterOrgSelect.value = "";
                } else if (key === "status") {
                    filterStatusSelect.value = "";
                }
                loadResults();
            });
        }

        tabCatalogBtn.addEventListener("click", () => switchView("catalog"));
        tabMineBtn.addEventListener("click", () => switchView("mine"));

        layoutGridBtn.addEventListener("click", () => switchLayout("grid"));
        layoutTableBtn.addEventListener("click", () => switchLayout("table"));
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

        updateLayoutButtonsUI();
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
