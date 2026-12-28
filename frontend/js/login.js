/**
 * ShareLab Login Page Controller
 */
(function () {
    "use strict";

    const alertContainer = document.getElementById("login-alert");
    const form = document.getElementById("login-form");
    const emailInput = document.getElementById("email");
    const passwordInput = document.getElementById("password");
    const emailError = document.getElementById("email-error");
    const passwordError = document.getElementById("password-error");
    const submitBtn = document.getElementById("login-submit");
    const spinner = document.getElementById("login-spinner");
    const submitText = document.getElementById("login-submit-text");
    const togglePasswordBtn = document.getElementById("toggle-password");
    const togglePasswordIcon = document.getElementById("toggle-password-icon");

    function showReasonMessage() {
        const params = new URLSearchParams(window.location.search);
        const reason = params.get("reason");
        if (reason === "session_expired") {
            ShareLabUI.showAlert(
                alertContainer,
                "Your session has expired or your account is no longer active. Please sign in again.",
                "warning"
            );
        } else if (reason === "logged_out") {
            ShareLabUI.showAlert(
                alertContainer,
                "You have been signed out successfully.",
                "info"
            );
        }
    }

    async function redirectIfAlreadyAuthenticated() {
        if (!ShareLabAuth.getToken()) {
            return;
        }
        try {
            const user = await ShareLabApi.getCurrentUser();
            ShareLabAuth.setCachedUser(user);
            window.location.href = "dashboard.html";
        } catch {
            ShareLabAuth.clearSession();
        }
    }

    function setLoading(isLoading) {
        submitBtn.disabled = isLoading;
        spinner.classList.toggle("d-none", !isLoading);
        submitText.textContent = isLoading ? "Signing in..." : "Sign In to Workspace";
    }

    function clearValidation() {
        emailInput.classList.remove("is-invalid");
        passwordInput.classList.remove("is-invalid");
        emailError.textContent = "Please enter a valid email address.";
        passwordError.textContent = "Please enter your password.";
    }

    function applyFieldErrors(fieldErrors) {
        if (!fieldErrors) {
            return;
        }
        if (fieldErrors.email) {
            emailInput.classList.add("is-invalid");
            emailError.textContent = fieldErrors.email;
        }
        if (fieldErrors.password) {
            passwordInput.classList.add("is-invalid");
            passwordError.textContent = fieldErrors.password;
        }
    }

    togglePasswordBtn.addEventListener("click", () => {
        const showing = passwordInput.type === "text";
        passwordInput.type = showing ? "password" : "text";
        togglePasswordIcon.className = showing ? "bi bi-eye" : "bi bi-eye-slash";
        togglePasswordBtn.setAttribute("aria-label", showing ? "Show password" : "Hide password");
    });

    form.addEventListener("submit", async (event) => {
        event.preventDefault();
        clearValidation();
        ShareLabUI.clearAlert(alertContainer);

        const email = emailInput.value.trim();
        const password = passwordInput.value;

        let valid = true;
        if (!email || !email.includes("@")) {
            emailInput.classList.add("is-invalid");
            emailError.textContent = "Please enter a valid email address.";
            valid = false;
        }
        if (!password) {
            passwordInput.classList.add("is-invalid");
            passwordError.textContent = "Please enter your password.";
            valid = false;
        }

        if (!valid) {
            return;
        }

        setLoading(true);
        try {
            const response = await ShareLabApi.login(email, password);
            ShareLabAuth.setSession(response);
            window.location.href = "dashboard.html";
        } catch (error) {
            if (error.fieldErrors) {
                applyFieldErrors(error.fieldErrors);
            }
            ShareLabUI.showAlert(
                alertContainer,
                error.message || "Invalid email or password.",
                "danger",
                error.fieldErrors
            );
            setLoading(false);
        }
    });

    document.addEventListener("DOMContentLoaded", () => {
        showReasonMessage();
        redirectIfAlreadyAuthenticated();
    });
})();
