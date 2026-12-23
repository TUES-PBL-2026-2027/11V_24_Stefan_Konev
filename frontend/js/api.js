/**
 * ShareLab REST API Client
 * Centralizes fetch requests, JWT Authorization headers, and uniform error parsing.
 */
(function (global) {
    "use strict";

    const TOKEN_STORAGE_KEY = "sharelab_token";
    const LOCAL_DEV_PORTS = new Set(["3000", "5500", "8081"]);

    function resolveApiBase() {
        if (typeof global.SHARELAB_API_BASE === "string" && global.SHARELAB_API_BASE.trim() !== "") {
            return global.SHARELAB_API_BASE.trim().replace(/\/+$/, "");
        }
        const { hostname, port } = global.location;
        if ((hostname === "localhost" || hostname === "127.0.0.1") && LOCAL_DEV_PORTS.has(port)) {
            return "http://localhost:8080";
        }
        // Same-origin default for Nginx reverse proxy (Docker Compose / Kubernetes)
        return "";
    }

    const API_BASE = resolveApiBase();

    class ApiError extends Error {
        constructor(status, message, fieldErrors = null, raw = null) {
            super(message || `Request failed with status ${status}.`);
            this.name = "ApiError";
            this.status = status;
            this.fieldErrors = fieldErrors;
            this.raw = raw;
        }
    }

    async function parseResponseBody(response) {
        if (response.status === 204) {
            return null;
        }
        const contentType = response.headers.get("content-type") || "";
        if (contentType.includes("application/json")) {
            try {
                return await response.json();
            } catch {
                return null;
            }
        }
        const text = await response.text();
        return text || null;
    }

    async function request(path, options = {}) {
        const {
            method = "GET",
            body = undefined,
            skipAuth = false,
            skipAuthRedirect = false
        } = options;

        const headers = {
            Accept: "application/json"
        };

        if (body !== undefined) {
            headers["Content-Type"] = "application/json";
        }

        if (!skipAuth) {
            const token = global.sessionStorage.getItem(TOKEN_STORAGE_KEY);
            if (token) {
                headers.Authorization = `Bearer ${token}`;
            }
        }

        let response;
        try {
            response = await fetch(`${API_BASE}${path}`, {
                method,
                headers,
                body: body !== undefined ? JSON.stringify(body) : undefined
            });
        } catch (networkError) {
            throw new ApiError(
                0,
                "Unable to reach the ShareLab server. Please verify the backend is running and try again.",
                null,
                networkError
            );
        }

        const data = await parseResponseBody(response);

        if (!response.ok) {
            const message = (data && typeof data === "object" && data.message)
                ? data.message
                : `Request failed (HTTP ${response.status}).`;
            const fieldErrors = (data && typeof data === "object" && data.fieldErrors)
                ? data.fieldErrors
                : null;

            if (response.status === 401 && !skipAuth && !skipAuthRedirect) {
                global.sessionStorage.removeItem(TOKEN_STORAGE_KEY);
                global.sessionStorage.removeItem("sharelab_user");
                global.location.href = "index.html?reason=session_expired";
            }

            throw new ApiError(response.status, message, fieldErrors, data);
        }

        return data;
    }

    function buildQueryString(params) {
        const searchParams = new URLSearchParams();
        if (!params) {
            return "";
        }
        Object.entries(params).forEach(([key, value]) => {
            if (value !== undefined && value !== null && String(value).trim() !== "") {
                searchParams.append(key, String(value).trim());
            }
        });
        const qs = searchParams.toString();
        return qs ? `?${qs}` : "";
    }

    const ShareLabApi = {
        ApiError,
        TOKEN_STORAGE_KEY,
        getApiBase: () => API_BASE,
        request,

        // Auth
        login(email, password) {
            return request("/api/auth/login", {
                method: "POST",
                body: { email, password },
                skipAuth: true,
                skipAuthRedirect: true
            });
        },
        getCurrentUser() {
            return request("/api/auth/me", { skipAuthRedirect: true });
        },

        // Reference Data & Organization Admin
        getCategories() {
            return request("/api/categories");
        },
        getOrganizations() {
            return request("/api/organizations");
        },
        getMyOrganization() {
            return request("/api/organizations/me");
        },
        updateMyOrganization(payload) {
            return request("/api/organizations/me", {
                method: "PUT",
                body: payload
            });
        },

        // Users (ORG_ADMIN only)
        getUsers() {
            return request("/api/users");
        },
        createMember(payload) {
            return request("/api/users", {
                method: "POST",
                body: payload
            });
        },
        deactivateUser(id) {
            return request(`/api/users/${encodeURIComponent(id)}/deactivate`, {
                method: "PATCH"
            });
        },
        reactivateUser(id) {
            return request(`/api/users/${encodeURIComponent(id)}/reactivate`, {
                method: "PATCH"
            });
        },

        // Equipment
        searchEquipment(filters = {}) {
            const qs = buildQueryString({
                name: filters.name,
                categoryId: filters.categoryId,
                organizationId: filters.organizationId
            });
            return request(`/api/equipment${qs}`);
        },
        getMyOrgEquipment() {
            return request("/api/equipment/mine");
        },
        getEquipmentById(id) {
            return request(`/api/equipment/${encodeURIComponent(id)}`);
        },
        createEquipment(payload) {
            return request("/api/equipment", {
                method: "POST",
                body: payload
            });
        },
        updateEquipment(id, payload) {
            return request(`/api/equipment/${encodeURIComponent(id)}`, {
                method: "PUT",
                body: payload
            });
        },
        deactivateEquipment(id) {
            return request(`/api/equipment/${encodeURIComponent(id)}/deactivate`, {
                method: "PATCH"
            });
        },
        reactivateEquipment(id) {
            return request(`/api/equipment/${encodeURIComponent(id)}/reactivate`, {
                method: "PATCH"
            });
        },

        // Reservations
        createReservation(payload) {
            return request("/api/reservations", {
                method: "POST",
                body: payload
            });
        },
        getMyReservations() {
            return request("/api/reservations/my");
        },
        getIncomingReservations() {
            return request("/api/reservations/incoming");
        },
        approveReservation(id) {
            return request(`/api/reservations/${encodeURIComponent(id)}/approve`, {
                method: "POST"
            });
        },
        rejectReservation(id) {
            return request(`/api/reservations/${encodeURIComponent(id)}/reject`, {
                method: "POST"
            });
        }
    };

    global.ShareLabApi = ShareLabApi;
})(window);
