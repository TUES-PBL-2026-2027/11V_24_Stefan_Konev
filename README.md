# ShareLab — Institutional Equipment Sharing Platform

> **Student:** Stefan Konev (`11V`, №24)  
> **Repository:** `TUES-PBL-2026-2027/11V_24_Stefan_Konev`  
> **Stack:** Java 21 · Spring Boot 3.5.16 · PostgreSQL 16 · Flyway · HTML5 / CSS3 / Bootstrap 5 / Vanilla JS · Nginx · Docker & Docker Compose · Kubernetes (K3d) · GitHub Actions + GHCR · VirtualBox Ubuntu Server 24.04 LTS

---

## Table of Contents

1. [Project Overview & Problem Statement](#1-project-overview--problem-statement)
2. [User Roles & Permissions Matrix](#2-user-roles--permissions-matrix)
3. [Functional Features & Core Business Rules](#3-functional-features--core-business-rules)
4. [Technology Stack](#4-technology-stack)
5. [System & Backend Layered Architecture](#5-system--backend-layered-architecture)
6. [Repository & Folder Structure](#6-repository--folder-structure)
7. [Database Schema & E/R Diagram](#7-database-schema--er-diagram)
8. [OOP Principles & SOLID Design](#8-oop-principles--solid-design)
9. [Design Patterns](#9-design-patterns)
10. [Authentication & Security Architecture](#10-authentication--security-architecture)
11. [REST API Reference](#11-rest-api-reference)
12. [Frontend Views & UX](#12-frontend-views--ux)
13. [Testing Suite & Running Tests](#13-testing-suite--running-tests)
14. [Local Development Setup (Without Docker)](#14-local-development-setup-without-docker)
15. [Docker & Docker Compose Setup](#15-docker--docker-compose-setup)
16. [VirtualBox Ubuntu Server VM Setup](#16-virtualbox-ubuntu-server-vm-setup)
17. [Kubernetes Deployment (K3d)](#17-kubernetes-deployment-k3d)
18. [Automated 3-Stage CI/CD Pipeline](#18-automated-3-stage-cicd-pipeline)
19. [Seeded Demo Accounts (`dev` Profile)](#19-seeded-demo-accounts-dev-profile)
20. [Useful Operations & Troubleshooting Commands](#20-useful-operations--troubleshooting-commands)
21. [Assessment Criteria & Defence Checklist](#21-assessment-criteria--defence-checklist)

---

## 1. Project Overview & Problem Statement

**ShareLab** is a web platform that enables educational institutions (schools, universities, and other educational organizations) to share unused physical equipment through structured, temporary reservations.

- **Problem:** Many educational institutions own physical equipment (laptops, 3D printers, cameras, projectors, monitors, etc.) that sits idle, while other institutions need that equipment temporarily without the budget to purchase it.
- **Solution:** Institutions publish available physical devices, browse and filter offerings from other institutions, submit inclusive date-range reservation requests, and approve or reject incoming requests with strict overlap and concurrency protection.

### Explicit MVP Scope Boundaries
ShareLab is **not** an e-commerce store. The following are intentionally **out of scope**:
- Sales, payments, pricing, or commercial transactions.
- Public self-registration or user-selected organizations/roles.
- A `PLATFORM_ADMIN` role.
- User-created equipment categories (6 predefined read-only categories are seeded via Flyway).
- Equipment `quantity` column (every physical device is its own record).
- Separate `is_available` boolean on equipment (availability is computed dynamically from overlapping `APPROVED` reservations and active flags).
- Equipment image uploads.
- Reservation cancellation or deletion (`CANCELLED` and `COMPLETED` statuses do not exist; completed approved reservations are identified by `end_date < today`).
- Extra tables beyond the 5 core tables (no separate history, notifications, or quantity tables).
- Microservices or external search engines.
- Frontend SPA frameworks (built strictly with HTML5, CSS3, Bootstrap 5, and Vanilla JS).

---

## 2. User Roles & Permissions Matrix

ShareLab enforces **exactly two roles**: `MEMBER` and `ORG_ADMIN`. Every user belongs to **exactly one organization**, and each organization has **at most one `ORG_ADMIN`** (enforced in PostgreSQL by the partial unique index `uq_users_one_org_admin_per_org`).

| Capability | `MEMBER` | `ORG_ADMIN` | Notes |
| --- | :---: | :---: | --- |
| Log in (if user & org are active) | Yes | Yes | Rejected if user or org is inactive |
| Browse, search, and filter active equipment | Yes | Yes | Only `ACTIVE` equipment of active orgs |
| View equipment details | Yes | Yes | Authenticated users only |
| Publish new equipment for own organization | Yes | Yes | Ownership auto-assigned to user's org |
| Edit own organization's equipment | No | Yes | Strictly scoped to own org |
| Deactivate / reactivate own organization's equipment | No | Yes | Soft lifecycle only (no physical delete) |
| Create reservation request (for *other* orgs' equipment) | Yes | Yes | Cannot reserve own org's equipment |
| View own reservation requests & history | Yes | Yes | All statuses (`PENDING`, `APPROVED`, `REJECTED`) |
| View incoming reservation requests for own org | No | Yes | Strictly scoped to own org |
| Approve / reject incoming reservation requests | No | Yes | Strictly scoped to own org |
| Create `MEMBER` accounts for own organization | No | Yes | Cannot create `ORG_ADMIN` |
| View, deactivate, and reactivate own org's `MEMBER` users | No | Yes | Never self or another organization |
| View and edit own organization's profile | No | Yes | Strictly scoped to own org |

### Hard Security Invariants
- No user can escalate or modify their own role through any API call.
- No user can edit/deactivate equipment or decide reservations belonging to another organization.
- Deactivated users—and users belonging to deactivated organizations—cannot log in or call any protected endpoint.
- UI hiding is never treated as security; every authorization and ownership check is independently enforced in the Spring Boot backend.

---

## 3. Functional Features & Core Business Rules

### Organizations (`SCHOOL`, `UNIVERSITY`, `OTHER`)
- Organizations and their initial `ORG_ADMIN` are provisioned via controlled onboarding (or `DevDataSeeder` strictly under the `dev` Spring profile).
- An `ORG_ADMIN` can view and update their own organization's profile (`name`, `type`, `address`, `contact_email`, `phone`).
- Organizations are deactivated (`is_active = false`), never physically deleted. Deactivating an organization blocks its users from logging in/accessing the API and hides its equipment from listings and new reservations.

### Users
- Fields: `full_name`, `email` (globally unique), `password_hash` (BCrypt), `role` (`MEMBER` | `ORG_ADMIN`), `organization_id`, `created_at`, `is_active`.
- Only `ORG_ADMIN` can create `MEMBER` accounts for their own organization and deactivate/reactivate their own organization's `MEMBER` accounts (never themselves).

### Categories (Seeded, Read-Only)
1. `Laptops`
2. `3D Printers`
3. `Cameras`
4. `Projectors`
5. `Monitors`
6. `Other`

### Equipment
- Each physical device is a separate record in `equipment` (e.g., 5 laptops = 5 rows).
- Condition values: `NEW`, `VERY_GOOD`, `GOOD`, `FAIR`. Status values: `ACTIVE`, `INACTIVE`.
- Both `MEMBER` and `ORG_ADMIN` can publish equipment (starts as `ACTIVE`). Only the owning organization's `ORG_ADMIN` can edit, deactivate, or reactivate it.
- Setting status to `INACTIVE` hides the device from listings, blocks new requests, prevents approval of existing `PENDING` requests (they may still be rejected), and preserves all reservation history.

### Combinable Equipment Search
- Authenticated users can search by optional, combinable filters: **name** (case-insensitive substring), **category** (`categoryId`), and **organization** (`organizationId`).
- Results always enforce `equipment.status = ACTIVE` AND `organization.is_active = true`.

### Reservations (Core Workflow)
- **Statuses:** `PENDING`, `APPROVED`, `REJECTED`. No cancellation or deletion.
- **Inclusive Date Ranges:** Both `start_date` and `end_date` are inclusive (`DATE`). One-day reservations (`start_date == end_date`) are valid.
- **Overlap Formula:** Two date ranges overlap if and only if:
  ```text
  newStart <= existingEnd AND newEnd >= existingStart
  ```
- **All 9 Creation Checks (`POST /api/reservations`):**
  1. Requester is authenticated.
  2. Requester is active (`user.is_active = true`).
  3. Requester's organization is active (`requesterOrg.is_active = true`).
  4. Target equipment exists.
  5. Target equipment is `ACTIVE` and its owning organization is active.
  6. Target equipment does **not** belong to the requester's own organization.
  7. `start_date >= LocalDate.now()` (not in the past).
  8. `end_date >= start_date`.
  9. The same user does **not** already have an overlapping `PENDING` request for the same equipment.
- **Overlapping `PENDING` Rules:** *Different* users may submit overlapping `PENDING` requests for the same device; the *same* user may only submit non-overlapping `PENDING` requests for the same device.
- **Approval (`POST /api/reservations/{id}/approve`) & Concurrency Protection:**
  - Runs inside `@Transactional` with a **`PESSIMISTIC_WRITE` lock** (`SELECT ... FOR UPDATE`) on the target `equipment` row so concurrent approvals cannot approve overlapping dates.
  - Verifies active `ORG_ADMIN` of the owning org, active owning org, `ACTIVE` equipment, active requester & requester org, `PENDING` status, and no overlapping `APPROVED` reservation.
  - On conflict: keeps status `PENDING` and returns HTTP `409 Conflict`.
  - On success: sets `status = APPROVED`, `decided_by_user_id`, and `decided_at`.
- **Rejection (`POST /api/reservations/{id}/reject`):**
  - Verifies active `ORG_ADMIN` of the owning org (and active owning org) and `PENDING` status.
  - Allowed even when the equipment is currently `INACTIVE`.
  - Sets `status = REJECTED`, `decided_by_user_id`, and `decided_at`.

---

## 4. Technology Stack

| Layer | Technology |
| --- | --- |
| **Backend** | Java 21, Spring Boot 3.5.16, Spring Web, Spring Security, Spring Data JPA, Hibernate, Bean Validation, Spring Boot Actuator (`/actuator/health` only), `jjwt` 0.12.6, Maven (`mvnw`) |
| **Database & Migrations** | PostgreSQL 16 (`postgres:16-alpine`), Flyway (`flyway-core`, `flyway-database-postgresql`) |
| **Testing** | JUnit 5, Mockito, Spring Security Test |
| **Frontend** | HTML5, CSS3, Bootstrap 5, Vanilla JavaScript, Nginx 1.27 (`nginxinc/nginx-unprivileged:1.27-alpine`) |
| **Containers** | Docker (multi-stage non-root builds), Docker Compose (`sharelab-net`, `sharelab-pgdata`) |
| **Orchestration** | Kubernetes on K3d (`StatefulSet`, `Deployment`, `Service`, `ConfigMap`, `Secret`, `PV`/`PVC`, `Namespace`) |
| **CI/CD** | GitHub Actions (3-stage workflow) + GitHub Container Registry (`ghcr.io`) + self-hosted runner |
| **Virtualization** | VirtualBox + Ubuntu Server 24.04 LTS |

---

## 5. System & Backend Layered Architecture

### High-Level Runtime Architecture

```mermaid
flowchart LR
    Browser["User Browser"]
    Frontend["Frontend Container (Nginx :8080, non-root)"]
    Backend["Backend Container (Spring Boot :8080, non-root)"]
    DB[("PostgreSQL 16 (:5432, internal only)")]

    Browser -- "HTTP" --> Frontend
    Frontend -- "Reverse Proxy /api/* (HTTP/JSON)" --> Backend
    Backend -- "Spring Data JPA / JDBC" --> DB
```

Nginx serves the static HTML/CSS/JS files and reverse-proxies all `/api/*` requests to `http://backend:8080/api/`. PostgreSQL is **never** exposed directly to the browser or outside the internal Docker/Kubernetes network.

### Backend 5-Layer Architecture (`com.sharelab`)

```text
presentation  ──▶  application  ──▶  domain  ◀──  infrastructure
                                                      ▲
                         config (wires everything) ───┘
```

| Package | Responsibility |
| --- | --- |
| `presentation` | REST controllers, request/response DTOs with Bean Validation, `GlobalExceptionHandler`, `ApiErrorResponse`. Never contains business logic or exposes JPA entities. |
| `application` | Use-case services (`AuthService`, `OrganizationService`, `UserService`, `CategoryService`, `EquipmentService`, `ReservationService`), `@Transactional` boundaries, ownership checks, orchestration. |
| `domain` | Entities (`Organization`, `User`, `Category`, `Equipment`, `Reservation`), enums, `EquipmentSearchCriteria`, domain exceptions, and **repository interfaces**. |
| `infrastructure` | Spring Data JPA interfaces (`SpringData*Repository`), persistence adapters (`Jpa*RepositoryAdapter`), and `EquipmentSpecifications`. |
| `config` | `SecurityConfig`, `JwtService`, `JwtAuthenticationFilter`, `AuthenticatedUser`, and `dev`-only `DevDataSeeder`. |

---

## 6. Repository & Folder Structure

```text
11V_24_Stefan_Konev/
├── .github/
│   └── workflows/
│       └── ci-cd.yml                 # 3-stage GitHub Actions pipeline
├── backend/
│   ├── Dockerfile                    # Multi-stage Maven + Temurin 21 JRE (non-root)
│   ├── .dockerignore
│   ├── pom.xml
│   ├── mvnw / mvnw.cmd / .mvn/
│   └── src/
│       ├── main/
│       │   ├── java/com/sharelab/
│       │   │   ├── ShareLabApplication.java
│       │   │   ├── config/
│       │   │   ├── domain/
│       │   │   │   ├── exception/
│       │   │   │   ├── model/
│       │   │   │   └── repository/
│       │   │   ├── application/
│       │   │   ├── infrastructure/persistence/
│       │   │   └── presentation/
│       │   └── resources/
│       │       ├── application.yml
│       │       └── db/migration/
│       │           ├── V1__init_schema.sql
│       │           └── V2__seed_categories.sql
│       └── test/java/com/sharelab/
│           ├── TestFixtures.java
│           ├── application/
│           │   ├── AuthServiceTest.java
│           │   ├── EquipmentServiceTest.java
│           │   ├── ReservationServiceTest.java
│           │   └── UserServiceTest.java
│           └── presentation/
│               └── SecurityAuthorizationTest.java
├── frontend/
│   ├── Dockerfile                    # Unprivileged Nginx 1.27 Alpine
│   ├── .dockerignore
│   ├── nginx.conf                    # Static files + /api/ proxy + /health
│   ├── index.html                    # Login page
│   ├── dashboard.html
│   ├── equipment.html                # Listing & combinable search filters
│   ├── equipment-detail.html         # Details & reservation request form
│   ├── equipment-form.html           # Create / edit / deactivate / reactivate
│   ├── my-reservations.html
│   ├── incoming-requests.html        # ORG_ADMIN approve / reject
│   ├── users.html                    # ORG_ADMIN member management & creation
│   ├── organization.html             # ORG_ADMIN organization profile
│   ├── css/styles.css
│   └── js/                           # api.js, auth.js, and page scripts
├── k8s/
│   ├── namespace.yaml
│   ├── configmap.yaml
│   ├── secret.example.yaml           # Template only (secret.yaml is gitignored)
│   ├── postgres-pv-pvc.yaml
│   ├── postgres-statefulset.yaml
│   ├── postgres-service.yaml
│   ├── backend-deployment.yaml
│   ├── backend-service.yaml
│   ├── frontend-deployment.yaml
│   └── frontend-service.yaml         # NodePort 30080
├── docs/
│   └── virtualbox-ubuntu-setup.md    # Step-by-step VM & K3d guide
├── docker-compose.yml
├── .env.example
├── .gitignore
├── SPEC.md
├── ARCHITECTURE.md
├── ROADMAP.md
└── README.md
```

---

## 7. Database Schema & E/R Diagram

PostgreSQL uses **exactly 5 tables**, managed exclusively via Flyway (`spring.jpa.hibernate.ddl-auto: validate`):
- `backend/src/main/resources/db/migration/V1__init_schema.sql`
- `backend/src/main/resources/db/migration/V2__seed_categories.sql`

```mermaid
erDiagram
    organizations ||--o{ users : "has"
    organizations ||--o{ equipment : "owns"
    categories ||--o{ equipment : "classifies"
    equipment ||--o{ reservations : "is reserved in"
    users ||--o{ reservations : "requests (requested_by_user_id)"
    users ||--o{ reservations : "decides (decided_by_user_id)"

    organizations {
        BIGINT id PK
        VARCHAR name
        VARCHAR type
        VARCHAR address
        VARCHAR contact_email
        VARCHAR phone
        TIMESTAMPTZ created_at
        BOOLEAN is_active
    }

    users {
        BIGINT id PK
        VARCHAR full_name
        VARCHAR email UK
        VARCHAR password_hash
        VARCHAR role
        BIGINT organization_id FK
        TIMESTAMPTZ created_at
        BOOLEAN is_active
    }

    categories {
        BIGINT id PK
        VARCHAR name UK
    }

    equipment {
        BIGINT id PK
        VARCHAR name
        TEXT description
        VARCHAR model
        VARCHAR condition
        BIGINT category_id FK
        BIGINT organization_id FK
        VARCHAR status
        TIMESTAMPTZ created_at
    }

    reservations {
        BIGINT id PK
        BIGINT equipment_id FK
        BIGINT requested_by_user_id FK
        DATE start_date
        DATE end_date
        VARCHAR status
        TIMESTAMPTZ created_at
        BIGINT decided_by_user_id FK
        TIMESTAMPTZ decided_at
        TEXT request_note
    }
```

### Key Database-Level Integrity Constraints
- **Single `ORG_ADMIN` per org:** `CREATE UNIQUE INDEX uq_users_one_org_admin_per_org ON users (organization_id) WHERE role = 'ORG_ADMIN';`
- **Valid enums:** `CHECK` constraints for `organizations.type`, `users.role`, `equipment.condition`, `equipment.status`, and `reservations.status`.
- **Date range integrity:** `CHECK (end_date >= start_date)`.
- **Decision field invariants:** `PENDING` requires `decided_by_user_id IS NULL AND decided_at IS NULL`; `APPROVED`/`REJECTED` require both to be `NOT NULL`.
- **Performance indexes:** `idx_reservations_equipment_status_dates`, `idx_reservations_requested_by`, `idx_equipment_category_id`, `idx_equipment_organization_id`, `idx_equipment_status`, `idx_users_organization_id`.

---

## 8. OOP Principles & SOLID Design

- **Encapsulation:** Entities use private fields without blind setters for sensitive state (`status`, `decidedBy`, `decidedAt`, `isActive`). State transitions happen through domain methods (e.g., `approve(...)`, `reject(...)`, `deactivate()`, `reactivate()`) that enforce invariants before mutating state.
- **Composition over Inheritance:** `Equipment` composes `Category` and `Organization`; `Reservation` composes `Equipment`, requester `User`, and decider `User`. Artificial inheritance trees (e.g., `BasePerson → Member / Admin`) are avoided because both roles share the exact same schema and differ only in permissions.
- **SRP (Single Responsibility):** Each service and controller handles a single domain concept (`AuthService`, `CategoryService`, `OrganizationService`, `UserService`, `EquipmentService`, `ReservationService`).
- **OCP (Open/Closed):** New equipment search criteria can be added as composable specifications in `EquipmentSpecifications` without rewriting existing query logic.
- **DIP (Dependency Inversion):** Application services depend on `domain.repository.*` interfaces rather than concrete Spring Data JPA classes; constructor injection is used everywhere.
- **ISP (Interface Segregation):** Each domain repository interface exposes only the methods needed for its aggregate.

---

## 9. Design Patterns

| Pattern | Problem Solved | Where Implemented |
| --- | --- | --- |
| **Repository Pattern** | Decouples business logic from Spring Data JPA / Hibernate so persistence details stay out of `application` services and services remain easy to unit-test with Mockito. | Interfaces in `domain/repository/` (`OrganizationRepository`, `UserRepository`, `CategoryRepository`, `EquipmentRepository`, `ReservationRepository`) and adapters in `infrastructure/persistence/` (`Jpa*RepositoryAdapter` wrapping `SpringData*Repository`). |
| **Specification Pattern** | Dynamically combines optional equipment search filters (name, category, organization) together with mandatory active-equipment and active-organization predicates without an explosion of repository methods. | `EquipmentSearchCriteria` (domain value object) + `EquipmentSpecifications` (`isActive()`, `hasActiveOrganization()`, `nameContains()`, `hasCategory()`, `hasOrganization()`). |

---

## 10. Authentication & Security Architecture

- **Stateless JWT (HMAC-SHA256 via `jjwt` 0.12.6):** Secret is supplied via the `JWT_SECRET` environment variable (minimum 32 characters).
- **Password Hashing:** `BCryptPasswordEncoder` — plaintext passwords are never stored or returned.
- **Client Flow:** `POST /api/auth/login` verifies credentials and active user/organization status, returning a signed token and user profile. The frontend stores the token in `sessionStorage` and sends `Authorization: Bearer <token>`.
- **Immediate Revocation on Every Request:** `JwtAuthenticationFilter` verifies the JWT signature and expiration, then checks PostgreSQL to confirm both `user.isActive == true` and `user.organization.isActive == true`. Deactivated accounts lose access immediately without waiting for token expiry.
- **Authorization:** Role rules enforced via Spring Security (`@PreAuthorize("hasRole('ORG_ADMIN')")`); organization ownership enforced in application services.
- **Actuator Hardening:** Only `/actuator/health` is exposed (used by Docker Compose healthchecks and Kubernetes probes).
- **Container Hardening:** Both backend and frontend containers run as non-root users (`appuser` and UID `101` respectively), with Kubernetes `allowPrivilegeEscalation: false` and `capabilities.drop: [ALL]`.

---

## 11. REST API Reference

Base path: `/api`

| Group | Method & Path | Access | Purpose |
| --- | --- | --- | --- |
| **Auth** | `POST /api/auth/login` | Public | Authenticate active user of active org; returns JWT + profile |
| | `GET /api/auth/me` | Authenticated | Return current authenticated user & org info |
| **Categories** | `GET /api/categories` | Authenticated | List the 6 predefined categories |
| **Organizations** | `GET /api/organizations` | Authenticated | List active organizations (filter dropdown) |
| | `GET /api/organizations/me` | `ORG_ADMIN` | View own organization profile |
| | `PUT /api/organizations/me` | `ORG_ADMIN` | Update own organization profile |
| **Users** | `GET /api/users` | `ORG_ADMIN` | List users in own organization |
| | `POST /api/users` | `ORG_ADMIN` | Create a new `MEMBER` account in own org |
| | `PATCH /api/users/{id}/deactivate` | `ORG_ADMIN` | Deactivate own org `MEMBER` (never self) |
| | `PATCH /api/users/{id}/reactivate` | `ORG_ADMIN` | Reactivate own org `MEMBER` (never self) |
| **Equipment** | `GET /api/equipment` | Authenticated | Combinable search (`?name=&categoryId=&organizationId=`) |
| | `GET /api/equipment/mine` | `ORG_ADMIN` | List all own org equipment (`ACTIVE` and `INACTIVE`) |
| | `GET /api/equipment/{id}` | Authenticated | Get equipment details |
| | `POST /api/equipment` | `MEMBER`, `ORG_ADMIN` | Publish new equipment for own org |
| | `PUT /api/equipment/{id}` | `ORG_ADMIN` | Edit own org equipment |
| | `PATCH /api/equipment/{id}/deactivate` | `ORG_ADMIN` | Deactivate own org equipment |
| | `PATCH /api/equipment/{id}/reactivate` | `ORG_ADMIN` | Reactivate own org equipment |
| **Reservations** | `POST /api/reservations` | `MEMBER`, `ORG_ADMIN` | Create a `PENDING` reservation request (other org's device) |
| | `GET /api/reservations/my` | `MEMBER`, `ORG_ADMIN` | View requester's own reservation history |
| | `GET /api/reservations/incoming` | `ORG_ADMIN` | View incoming requests for own org's equipment |
| | `POST /api/reservations/{id}/approve` | `ORG_ADMIN` | Approve `PENDING` request (`PESSIMISTIC_WRITE` lock) |
| | `POST /api/reservations/{id}/reject` | `ORG_ADMIN` | Reject `PENDING` request |
| **Health** | `GET /actuator/health` | Public | Spring Boot Actuator health endpoint |

---

## 12. Frontend Views & UX

Built with **HTML5, CSS3, Bootstrap 5, and Vanilla JavaScript** (zero hardcoded mock data — all views talk to the live REST API via `frontend/js/api.js` and `frontend/js/auth.js`):

| File | Covers Specification View(s) | Access |
| --- | --- | --- |
| `index.html` | 1. Login | Public |
| `dashboard.html` | 3. Role-aware Dashboard | Authenticated |
| `equipment.html` | 4. Equipment Listing & combinable search/filter | Authenticated |
| `equipment-detail.html` | 5. Equipment Details + 8. Reservation Request form | Authenticated |
| `equipment-form.html` | 6. Create Equipment + 7. Edit / Deactivate / Reactivate | Authenticated (`ORG_ADMIN` for edit/lifecycle) |
| `my-reservations.html` | 9. My Reservations & history | Authenticated |
| `incoming-requests.html` | 10. Incoming Reservation Requests (Approve / Reject) | `ORG_ADMIN` |
| `users.html` | 2. Controlled User Creation + 11. User Management | `ORG_ADMIN` |
| `organization.html` | 12. Organization Profile (view & edit) | `ORG_ADMIN` |

---

## 13. Testing Suite & Running Tests

Framework: **JUnit 5 + Mockito + Spring Security Test**.

| Test Class | Tests | Scope |
| --- | :---: | --- |
| `AuthServiceTest.java` | 9 | Login success, bad credentials, inactive user, inactive org, `/me` |
| `EquipmentServiceTest.java` | 15 | Publish, edit (`ORG_ADMIN` vs `MEMBER`), deactivate/reactivate, search criteria delegation, cross-org denial |
| `ReservationServiceTest.java` | 32 | All 9 creation checks, past date, end < start, 1-day, adjacent boundaries, overlapping `PENDING` rules, approve/reject, conflict (`409`), inactive equipment/user/org, wrong org admin, decision fields |
| `UserServiceTest.java` | 8 | Create `MEMBER`, prevent `ORG_ADMIN` creation, deactivate/reactivate, prevent self-deactivation, cross-org denial |
| `SecurityAuthorizationTest.java` | 11 | Authorized/unauthorized roles (`401`/`403`), cross-org access denial, inactive user/org blocking, role escalation prevention |
| **Total** | **75** | Complete coverage of `SPEC.md` Section 6 |

Run all tests (requires **Java 21**):
```bash
cd backend
./mvnw test
```
On Windows PowerShell:
```powershell
cd backend
.\mvnw.cmd test
```

---

## 14. Local Development Setup (Without Docker)

1. Ensure **Java 21** and a local **PostgreSQL 16** database (`sharelab`) are installed.
2. Set the required environment variables (see `.env.example`):
   - `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USERNAME`, `DB_PASSWORD`
   - `JWT_SECRET` (at least 32 characters)
   - `SPRING_PROFILES_ACTIVE=dev`
3. Start the backend:
   ```bash
   cd backend
   ./mvnw spring-boot:run
   ```
   Flyway automatically applies `V1__init_schema.sql` and `V2__seed_categories.sql`, and `DevDataSeeder` seeds the demo organizations and users when `organizations` is empty.
4. Serve `frontend/` via a static server or Nginx configured with `frontend/nginx.conf`.

---

## 15. Docker & Docker Compose Setup

- **`backend/Dockerfile`:** Multi-stage build (`maven:3.9-eclipse-temurin-21-alpine` → `eclipse-temurin:21-jre-alpine`), non-root user `appuser`, `MaxRAMPercentage=75.0`, `/actuator/health` healthcheck.
- **`frontend/Dockerfile`:** `nginxinc/nginx-unprivileged:1.27-alpine` running as UID `101` on port `8080`, proxying `/api/` → `http://backend:8080/api/`, `/health` healthcheck.
- **`docker-compose.yml`:** Custom bridge network `sharelab-net`, persistent named volume `sharelab-pgdata`, PostgreSQL **not** exposed to the host, healthcheck-ordered startup (`postgres` → `backend` → `frontend`).

```bash
# 1. Create .env from the template and replace placeholder passwords/secrets
cp .env.example .env

# 2. Build and start the full stack
docker compose up --build -d

# 3. Verify all containers are healthy
docker compose ps

# 4. Verify persistence across restarts
docker compose down
docker compose up -d
```

Open `http://localhost:8080` in your browser.

---

## 16. VirtualBox Ubuntu Server VM Setup

ShareLab runs on a single **VirtualBox Ubuntu Server 24.04 LTS** VM (2–4 vCPUs, 4–6 GB RAM, 30 GB disk) hosting Docker Engine, Docker Compose, `kubectl`, the local **K3d** Kubernetes cluster, and the GitHub Actions self-hosted runner.

NAT port forwarding rules:
- `2222 -> 22` (SSH)
- `8080 -> 8080` (Docker Compose frontend)
- `30080 -> 30080` (Kubernetes NodePort frontend)

Full step-by-step setup instructions are documented in [`docs/virtualbox-ubuntu-setup.md`](docs/virtualbox-ubuntu-setup.md).

---

## 17. Kubernetes Deployment (K3d)

All manifests live in `k8s/` inside namespace `sharelab`:

| Manifest | Resource(s) | Purpose |
| --- | --- | --- |
| `namespace.yaml` | `Namespace` (`sharelab`) | Isolates all ShareLab resources |
| `configmap.yaml` | `ConfigMap` (`sharelab-config`) | Non-sensitive config (`DB_HOST`, `DB_PORT`, `DB_NAME`, `SPRING_PROFILES_ACTIVE`, `JWT_EXPIRATION_MS`, `CORS_ALLOWED_ORIGINS`) |
| `secret.example.yaml` | `Secret` template (`sharelab-secret`) | Template only — real `k8s/secret.yaml` is gitignored |
| `postgres-pv-pvc.yaml` | `PersistentVolume` + `PersistentVolumeClaim` | 2Gi `hostPath` at `/var/lib/sharelab/pgdata` (`Retain` policy) |
| `postgres-statefulset.yaml` | `StatefulSet` (`postgres`) | PostgreSQL 16 with `PGDATA` subdirectory and readiness/liveness probes |
| `postgres-service.yaml` | `Service` (`postgres`, `ClusterIP`) | Internal-only database access on port `5432` |
| `backend-deployment.yaml` | `Deployment` (`backend`) | Spring Boot API with startup/readiness/liveness probes and dropped Linux capabilities |
| `backend-service.yaml` | `Service` (`backend`, `ClusterIP`) | Internal-only API access on port `8080` |
| `frontend-deployment.yaml` | `Deployment` (`frontend`) | Non-root Nginx (`runAsUser: 101`) with `/health` probes |
| `frontend-service.yaml` | `Service` (`frontend`, `NodePort`) | Exposes the full app on port `30080` |

Quick deploy (after creating `k8s/secret.yaml` from `k8s/secret.example.yaml`):
```bash
kubectl apply -f k8s/namespace.yaml -f k8s/configmap.yaml -f k8s/secret.yaml
kubectl apply -f k8s/postgres-pv-pvc.yaml -f k8s/postgres-statefulset.yaml -f k8s/postgres-service.yaml
kubectl rollout status statefulset/postgres -n sharelab --timeout=120s
kubectl apply -f k8s/backend-deployment.yaml -f k8s/backend-service.yaml
kubectl rollout status deployment/backend -n sharelab --timeout=180s
kubectl apply -f k8s/frontend-deployment.yaml -f k8s/frontend-service.yaml
kubectl rollout status deployment/frontend -n sharelab --timeout=120s
```

Verify persistence across PostgreSQL pod deletion:
```bash
kubectl delete pod postgres-0 -n sharelab
kubectl rollout status statefulset/postgres -n sharelab --timeout=120s
kubectl exec -n sharelab statefulset/postgres -- \
  psql -U sharelab -d sharelab -c "SELECT id, name, status FROM equipment ORDER BY id DESC LIMIT 5;"
```

Access ShareLab at `http://localhost:30080` (NAT port forward) or `http://<VM_IP>:30080` (Bridged).

---

## 18. Automated 3-Stage CI/CD Pipeline

Defined in [`.github/workflows/ci-cd.yml`](.github/workflows/ci-cd.yml). Triggered on every `push` to `main` (PRs run Stage 1 only) and via manual `workflow_dispatch`.

```mermaid
flowchart LR
    Push["Push to main"] --> S1["Stage 1: Build & Test (ubuntu-latest)"]
    S1 --> S2["Stage 2: Containerize & Push to GHCR (ubuntu-latest)"]
    S2 --> S3["Stage 3: Deploy to K3d (self-hosted Ubuntu VM)"]
```

| Stage | Runner | What It Does |
| --- | --- | --- |
| **1 — Build & Test** | `ubuntu-latest` | Sets up Temurin Java 21, runs `./mvnw -B test` (75 tests), verifies all 9 HTML pages exist, checks every `frontend/js/*.js` file with `node --check`, and validates `frontend/nginx.conf` (`/api/` proxy and `/health`). Stops on any failure. |
| **2 — Containerize & Push** | `ubuntu-latest` | Logs in to `ghcr.io` with `GITHUB_TOKEN`, builds and pushes `sharelab-backend` and `sharelab-frontend` tagged with the immutable commit SHA `${{ github.sha }}` (and `:latest`). |
| **3 — Deploy to Kubernetes** | `self-hosted` (Ubuntu VM) | Logs in to `ghcr.io`, pulls the exact `:${{ github.sha }}` images, imports them into K3d (`k3d image import`), verifies `sharelab-secret` exists, applies manifests with `:latest` substituted to `:${{ github.sha }}`, waits for `kubectl rollout status`, and verifies `http://localhost:30080/health`. |

---

## 19. Seeded Demo Accounts (`dev` Profile)

`DevDataSeeder` runs **only** when `SPRING_PROFILES_ACTIVE=dev` and the `organizations` table is empty.  
All seeded accounts share the demo password: **`Password123!`**

| Full Name | Email | Role | Organization | User Active | Org Active |
| --- | --- | --- | --- | :---: | :---: |
| Elena Georgieva | `admin@sths.edu.bg` | `ORG_ADMIN` | Sofia Technical High School | Yes | Yes |
| Ivan Petrov | `member@sths.edu.bg` | `MEMBER` | Sofia Technical High School | Yes | Yes |
| Nikolay Ivanov | `inactive.member@sths.edu.bg` | `MEMBER` | Sofia Technical High School | **No** | Yes |
| Maria Dimitrova | `admin@pulab.edu.bg` | `ORG_ADMIN` | Plovdiv University Lab | Yes | Yes |
| Georgi Stoyanov | `member@pulab.edu.bg` | `MEMBER` | Plovdiv University Lab | Yes | Yes |
| Petar Todorov | `admin@archived.edu.bg` | `ORG_ADMIN` | Varna Archived Institute | Yes | **No** |

> The inactive member and inactive organization accounts exist specifically to demonstrate that authentication and API access are rejected for deactivated users/organizations.

---

## 20. Useful Operations & Troubleshooting Commands

```bash
# Inspect all Kubernetes resources in the sharelab namespace
kubectl get all,pv,pvc,configmap,secret -n sharelab

# Tail logs
kubectl logs -n sharelab -f deployment/backend
kubectl logs -n sharelab -f deployment/frontend
kubectl logs -n sharelab -f statefulset/postgres

# Inspect recent cluster events and pod details
kubectl get events -n sharelab --sort-by=.lastTimestamp
kubectl describe pod -n sharelab -l app=backend

# Check database schema and seeded categories
kubectl exec -n sharelab statefulset/postgres -- \
  psql -U sharelab -d sharelab -c "\dt" -c "SELECT * FROM categories;"

# Check GitHub Actions self-hosted runner service on the Ubuntu VM
cd ~/actions-runner && sudo ./svc.sh status
```

---

## 21. Assessment Criteria & Defence Checklist

### Subject 1: Software Development (100 pts)
- **Architecture & Structure (20 pts):** 5-layer modular monolith (`presentation`, `application`, `domain`, `infrastructure`, `config`), separate frontend communicating via REST + Nginx proxy.
- **OOP / SOLID (15 pts):** Encapsulated state transitions, composition over inheritance, SRP/OCP/DIP, constructor injection.
- **Design Patterns (15 pts):** Repository Pattern + Specification Pattern genuinely implemented and documented.
- **Clean Code (20 pts):** DTO separation, Bean Validation, centralized `GlobalExceptionHandler`, zero hardcoded mock data.
- **Testing (10 pts):** 75 JUnit 5 + Mockito + Spring Security tests across 5 test classes runnable with `./mvnw test`.
- **Git & Documentation (10 pts):** Clean milestone-based commit history, `SPEC.md`, `ARCHITECTURE.md`, `ROADMAP.md`, `docs/virtualbox-ubuntu-setup.md`, and this `README.md`.
- **Defence (10 pts):** Explain overlap formula, `PESSIMISTIC_WRITE` concurrency locking, JWT + per-request DB active checks, and both design patterns.

### Subject 2: Virtualization & Cloud Technologies (100 pts)
- **Docker & Docker Compose (25 pts):** Multi-stage non-root Dockerfiles, custom `sharelab-net` network, persistent `sharelab-pgdata` volume, healthchecks, DB not exposed to host.
- **Local Kubernetes Cluster & Manifests (25 pts):** K3d cluster, `namespace`, `configmap`, `secret` (gitignored), `PV`/`PVC`, `StatefulSet`, `Deployment`s, `ClusterIP` + `NodePort` (`30080`), probes.
- **Automated 3-Stage CI/CD Pipeline (25 pts):** Stage 1 build/test, Stage 2 GHCR push with immutable `${{ github.sha }}` tag, Stage 3 self-hosted runner K3d rollout + verification.
- **Defence & Live Demo (25 pts):**
  1. Show `kubectl get all,pv,pvc -n sharelab` (all Running/Bound).
  2. Delete `postgres-0`, wait for recovery, confirm data persists in browser.
  3. Make a small visible change, `git push`, show all 3 GitHub Actions stages succeed, and refresh `http://localhost:30080`.
