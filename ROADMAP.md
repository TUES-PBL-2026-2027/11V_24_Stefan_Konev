# ShareLab — Step-by-Step Build Roadmap (`ROADMAP.md`)

> **Status:** Completed — all 12 milestones (M1–M12) implemented and verified.  
> **Workflow:** Each milestone is sized for **one focused chat session**, ends in a working/verifiable state, and maps to small, meaningful Git commits.

---

## Dependency Overview

```mermaid
flowchart TD
    M1["M1: Project Foundation & DB Migrations"]
    M2["M2: Domain Entities & Repository Adapters"]
    M3["M3: Authentication & Security"]
    M4["M4: Organizations, Users & Categories API"]
    M5["M5: Equipment API & Specification Search"]
    M6["M6: Reservations API & Concurrency Locking"]
    M7["M7: Unit & Security Test Suite"]
    M8["M8: Frontend — Auth, Dashboard & Equipment UI"]
    M9["M9: Frontend — Reservations & Org Admin UI"]
    M10["M10: Docker & Docker Compose"]
    M11["M11: VirtualBox VM & Kubernetes Deployment"]
    M12["M12: CI/CD Pipeline, README & Defence Prep"]

    M1 --> M2 --> M3
    M3 --> M4 --> M5 --> M6 --> M7
    M6 --> M8 --> M9
    M7 --> M10
    M9 --> M10
    M10 --> M11 --> M12
```

---

## Milestone 1 — Project Foundation & Database Migrations
**Depends on:** Plan approval  
**Goal:** Establish the repository hygiene, Spring Boot 3 / Java 21 Maven project, package layout, PostgreSQL connection, and Flyway migrations.

- **Tasks:**
  - Add `.gitignore` (Java/Maven, IDE files, `.env`, secrets, build outputs).
  - Initialize Spring Boot Maven project in `backend/` with Maven Wrapper (`mvnw`).
  - Create the 5-layer package structure (`presentation`, `application`, `domain`, `infrastructure`, `config`).
  - Configure `application.yml` with environment-variable placeholders for PostgreSQL.
  - Add `V1__init_schema.sql` (all 5 tables, constraints, partial unique index) and `V2__seed_categories.sql`.
  - Configure Spring Boot Actuator exposing only `/actuator/health`.
- **Definition of Done:** Backend compiles (`./mvnw compile`), connects to a local PostgreSQL instance, applies Flyway migrations cleanly, and seeds the 6 categories.
- **Planned Commits:**
  - `chore: add gitignore and project documentation`
  - `chore: initialize Spring Boot backend project structure`
  - `feat: add PostgreSQL Flyway schema and category seed migrations`

---

## Milestone 2 — Domain Entities & Repository Layer
**Depends on:** M1  
**Goal:** Implement the 5 domain entities, enums, domain exceptions, domain repository interfaces, and JPA persistence adapters (**Repository Pattern**).

- **Tasks:**
  - Implement enums: `OrganizationType`, `UserRole`, `EquipmentCondition`, `EquipmentStatus`, `ReservationStatus`.
  - Implement encapsulated domain entities: `Organization`, `User`, `Category`, `Equipment`, `Reservation` (with domain state-transition methods and no unrestricted status setters).
  - Define domain repository interfaces in `domain/repository/` and implement `Jpa*RepositoryAdapter` + `SpringData*Repository` in `infrastructure/persistence/`.
  - Add `EquipmentSearchCriteria` value object.
  - Add centralized `GlobalExceptionHandler` and `ApiErrorResponse` DTO.
- **Definition of Done:** Application starts cleanly with Hibernate schema validation (`ddl-auto: validate`) passing against the Flyway-created schema.
- **Planned Commits:**
  - `feat: add domain entities, enums, and domain exceptions`
  - `feat: implement repository interfaces and JPA persistence adapters`
  - `feat: add global API exception handler`

---

## Milestone 3 — Authentication & Security Foundation
**Depends on:** M2  
**Goal:** Configure Spring Security, BCrypt password hashing, Stateless JWT authentication (`sessionStorage` + `Authorization: Bearer <token>`), per-request DB active user/org enforcement, and `dev`-only onboarding seeder.

- **Tasks:**
  - Configure `SecurityConfig` with `BCryptPasswordEncoder`, role-based rules, and unauthorized/forbidden JSON responses.
  - Implement login (`POST /api/auth/login`) and current-user (`GET /api/auth/me`) endpoints + DTOs.
  - Enforce `user.isActive` and `organization.isActive` on both login and every authenticated request.
  - Add `DevDataSeeder` (active only under `dev` profile) to seed 2–3 sample institutions and initial `ORG_ADMIN` / `MEMBER` accounts for local testing & demo.
- **Definition of Done:** Active users can log in and call `/api/auth/me`; inactive users or users of inactive organizations are rejected; bad credentials return `401`.
- **Planned Commits:**
  - `feat: configure Spring Security and password hashing`
  - `feat: implement authentication endpoints and active-account checks`
  - `chore: add dev-profile onboarding seed data`

---

## Milestone 4 — Organizations, Users & Categories API
**Depends on:** M3  
**Goal:** Implement read-only Categories API, Organization profile management (`ORG_ADMIN`), and controlled `MEMBER` user management (`ORG_ADMIN`).

- **Tasks:**
  - `CategoryService` & `CategoryController` (`GET /api/categories`).
  - `OrganizationService` & `OrganizationController` (`GET /api/organizations`, `GET/PUT /api/organizations/me`).
  - `UserService` & `UserController` (`GET /api/users`, `POST /api/users` creating `MEMBER` only, `PATCH /api/users/{id}/deactivate`, `PATCH /api/users/{id}/reactivate` scoped to own org `MEMBER`s, never self).
  - Request/response DTOs with Bean Validation (`@NotBlank`, `@Email`, `@Size`, etc.).
- **Definition of Done:** `ORG_ADMIN` can view/update their org profile and create `MEMBER` accounts in their org; `MEMBER` cannot access admin endpoints; no user can escalate roles or access another org's data.
- **Planned Commits:**
  - `feat: add categories and organization profile endpoints`
  - `feat: implement ORG_ADMIN member account management`

---

## Milestone 5 — Equipment API & Specification Search
**Depends on:** M4  
**Goal:** Implement equipment publishing, editing, deactivation/reactivation, and dynamic multi-filter search (**Specification Pattern**).

- **Tasks:**
  - Implement `EquipmentSpecifications` (`isActive`, `hasActiveOrganization`, `nameContains`, `hasCategory`, `hasOrganization`).
  - Implement `EquipmentService` & `EquipmentController`:
    - `GET /api/equipment` (combinable filters, active equipment of active orgs only).
    - `GET /api/equipment/mine` (`ORG_ADMIN` view of all own org equipment).
    - `GET /api/equipment/{id}`.
    - `POST /api/equipment` (`MEMBER` & `ORG_ADMIN`, auto-assigned to user's org).
    - `PUT /api/equipment/{id}`, `PATCH /api/equipment/{id}/deactivate`, `PATCH /api/equipment/{id}/reactivate` (`ORG_ADMIN` of owning org only).
- **Definition of Done:** All equipment CRUD/lifecycle endpoints work with strict org ownership enforcement; combinable search filters return accurate results.
- **Planned Commits:**
  - `feat: implement EquipmentSpecifications for combinable search`
  - `feat: add equipment publishing, editing, and lifecycle endpoints`

---

## Milestone 6 — Reservations API & Concurrency Protection
**Depends on:** M5  
**Goal:** Implement the complete reservation lifecycle, all 9 creation checks, inclusive overlap detection, approval/rejection with pessimistic locking, and history queries.

- **Tasks:**
  - Implement `ReservationService` & `ReservationController`:
    - `POST /api/reservations` with all 9 business-rule validations.
    - `GET /api/reservations/my` (requester's full history).
    - `GET /api/reservations/incoming` (`ORG_ADMIN` incoming requests for own org).
    - `POST /api/reservations/{id}/approve` inside `@Transactional` with `PESSIMISTIC_WRITE` lock on `equipment`, active check, `PENDING` check, and `APPROVED` overlap check.
    - `POST /api/reservations/{id}/reject` inside `@Transactional` with ownership and `PENDING` checks.
  - Ensure `decided_by_user_id` and `decided_at` strictly satisfy DB constraints.
- **Definition of Done:** End-to-end reservation flow works via REST client (create, overlapping PENDING rules, approve, conflict rejection, reject, history).
- **Planned Commits:**
  - `feat: implement reservation creation and overlap validation`
  - `feat: add reservation approval with pessimistic locking and rejection`

---

## Milestone 7 — Unit & Security Test Suite
**Depends on:** M6  
**Goal:** Build comprehensive JUnit 5 + Mockito unit tests and Spring Security authorization tests covering every required scenario in `SPEC.md` Section 6.

- **Tasks:**
  - `ReservationServiceTest`: all 15+ reservation scenarios (past date, end < start, 1-day, inactive equipment, inactive user/org, own org, same-user overlap, different-user overlap, approve, reject, conflict with approved, wrong org admin, approve inactive equipment, decision fields).
  - `EquipmentServiceTest`: creation, `ORG_ADMIN` edit, `MEMBER` edit rejected, deactivate/reactivate, search criteria delegation, cross-org restriction.
  - `UserServiceTest` & `SecurityAuthorizationTest`: role access, denied access, cross-org denial, inactive user denial, role escalation denial.
- **Definition of Done:** `./mvnw test` executes cleanly and passes 100% of tests with zero failures.
- **Planned Commits:**
  - `test: add reservation business rules and conflict unit tests`
  - `test: add equipment and user service unit tests`
  - `test: add security and role authorization tests`

---

## Milestone 8 — Frontend Part 1: Auth, Dashboard & Equipment UI
**Depends on:** M6  
**Goal:** Build the separate HTML5/CSS3/Bootstrap 5/Vanilla JS frontend foundation, login, dashboard, equipment catalog with combinable filters, equipment details, and create/edit equipment views.

- **Tasks:**
  - Shared `api.js` (REST client, auth header, uniform error display) and `auth.js` (role-aware navbar, auth guard, logout).
  - Pages: `index.html` (Login), `dashboard.html`, `equipment.html` (search by name, category, institution), `equipment-detail.html`, `equipment-form.html` (create for all, edit/deactivate/reactivate for `ORG_ADMIN`).
  - `nginx.conf` configured to serve static files and proxy `/api/*` to the backend.
- **Definition of Done:** User can log in, browse/search/filter real equipment from the backend, view details, publish new devices, and (as `ORG_ADMIN`) edit/deactivate/reactivate own org's devices.
- **Planned Commits:**
  - `feat: add frontend layout, API client, and login/dashboard views`
  - `feat: add equipment catalog, filters, details, and management views`

---

## Milestone 9 — Frontend Part 2: Reservations & Organization Admin UI
**Depends on:** M8  
**Goal:** Complete all remaining frontend views connected to the live REST API.

- **Tasks:**
  - Reservation request form on `equipment-detail.html` (date range + note + validation feedback).
  - `my-reservations.html` (status badges, upcoming/completed indicators).
  - `incoming-requests.html` (`ORG_ADMIN` approve/reject with confirmation dialogs & conflict error messages).
  - `users.html` (`ORG_ADMIN` list members & create new `MEMBER` form).
  - `organization.html` (`ORG_ADMIN` view & edit organization profile).
- **Definition of Done:** All 12 required views from the specification work end-to-end against the real backend with zero hardcoded mock data.
- **Planned Commits:**
  - `feat: add reservation request, my reservations, and incoming requests views`
  - `feat: add ORG_ADMIN user management and organization profile views`

---

## Milestone 10 — Docker & Docker Compose
**Depends on:** M7, M9  
**Goal:** Containerize backend and frontend with multi-stage non-root Dockerfiles and run the full stack via Docker Compose.

- **Tasks:**
  - Create `backend/Dockerfile` & `backend/.dockerignore` (multi-stage Maven + Temurin 21 JRE, non-root).
  - Create `frontend/Dockerfile` & `frontend/.dockerignore` (Nginx serving static files + reverse proxy, non-root).
  - Create `docker-compose.yml` & `.env.example` (custom network `sharelab-net`, persistent `sharelab-pgdata` volume, healthchecks, DB not exposed externally).
  - Verify full stack startup (`docker compose up --build`), persistence across restarts, and end-to-end UI flow.
- **Definition of Done:** `docker compose up --build` starts PostgreSQL, backend, and frontend cleanly; full app works in the browser; DB data persists after `docker compose down && docker compose up`.
- **Planned Commits:**
  - `build: add backend and frontend multi-stage Dockerfiles`
  - `build: add Docker Compose setup with custom network and persistent volume`

---

## Milestone 11 — VirtualBox Ubuntu Server VM & Kubernetes Deployment
**Depends on:** M10  
**Goal:** Set up the Ubuntu Server VM (guided), deploy ShareLab to a local Kubernetes cluster, and verify persistent storage and browser access.

- **Tasks:**
  - Document VirtualBox + Ubuntu Server setup in `docs/virtualbox-ubuntu-setup.md` (VM sizing, Docker, `kubectl`, local K8s cluster — K3d/Minikube).
  - Create `k8s/` manifests: `namespace.yaml`, `configmap.yaml`, `secret.example.yaml`, `postgres-pv-pvc.yaml`, `postgres-statefulset.yaml`, `postgres-service.yaml`, `backend-deployment.yaml`, `backend-service.yaml`, `frontend-deployment.yaml`, `frontend-service.yaml` (NodePort).
  - Deploy to local cluster, verify Pods/Services/logs, test PostgreSQL Pod restart persistence, and verify browser access.
- **Definition of Done:** All Pods are `Running`/`Ready`, frontend communicates with backend and PostgreSQL, data survives Postgres Pod deletion, and app loads in the browser.
- **Planned Commits:**
  - `feat: add Kubernetes manifests for PostgreSQL, backend, and frontend`
  - `docs: add VirtualBox and Ubuntu Server setup guide`

---

## Milestone 12 — CI/CD Pipeline, Final README & Defence Preparation
**Depends on:** M11  
**Goal:** Implement and verify the real 3-stage GitHub Actions pipeline, complete the comprehensive `README.md`, and prepare defence notes.

- **Tasks:**
  - Set up self-hosted GitHub Actions runner on the Ubuntu Server VM and configure GHCR + repository secrets.
  - Create `.github/workflows/ci-cd.yml`:
    - Stage 1: Build & Test (`./mvnw test` + frontend checks).
    - Stage 2: Containerize & Push to `ghcr.io` tagged with `${{ github.sha }}`.
    - Stage 3: Deploy to local Kubernetes cluster + `kubectl rollout status`.
  - Run a live end-to-end demo (small visible change → push → pipeline runs → K8s rollout → verified in browser).
  - Write complete `README.md` covering all 21 required sections (architecture diagram, E/R diagram, OOP/SOLID, both design patterns, testing, Docker, Kubernetes, CI/CD, VM setup, useful commands, defence checklist).
- **Definition of Done:** Automated CI/CD pipeline succeeds end-to-end on a real push; `README.md` matches the exact implementation; all assessment checklists satisfied.
- **Planned Commits:**
  - `ci: add GitHub Actions build, containerize, and Kubernetes deploy workflow`
  - `docs: complete README with architecture, database, DevOps, and defence guide`
