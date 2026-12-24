# ShareLab — System Architecture & Database Schema (`ARCHITECTURE.md`)

> **Status:** Approved architecture (reconciled with the submitted E/R model and project proposal).

---

## 1. High-Level Architecture

ShareLab is a **Layered Modular Monolith** composed of three runtime components:

```mermaid
flowchart LR
    Browser["User Browser"]
    Frontend["Frontend Container (Nginx + HTML5/CSS3/Bootstrap 5/Vanilla JS)"]
    Backend["Backend Container (Java 21 + Spring Boot REST API)"]
    DB[("PostgreSQL Database")]

    Browser -- "HTTP / HTTPS" --> Frontend
    Frontend -- "Reverse Proxy /api/* (HTTP/JSON)" --> Backend
    Backend -- "JPA / Hibernate (JDBC)" --> DB
```

- **Browser ↔ Frontend:** Serves static HTML/CSS/JS via Nginx.
- **Frontend ↔ Backend:** Nginx reverse-proxies `/api/*` requests to the Spring Boot REST API over HTTP/JSON (eliminating hardcoded backend hosts and avoiding CORS issues in Docker Compose & Kubernetes).
- **Backend ↔ PostgreSQL:** Spring Data JPA / Hibernate communicates with PostgreSQL over an internal network. The frontend **never** connects directly to PostgreSQL.

---

## 2. Technology Stack

| Layer | Technology | Notes |
| --- | --- | --- |
| **Backend** | Java 21, Spring Boot 3.x, Spring Web, Spring Security, Spring Data JPA, Hibernate, Bean Validation, Spring Boot Actuator (health endpoint only), `jjwt`, Maven | REST API (HTTP/JSON), constructor DI, stateless JWT |
| **Migrations** | Flyway (`flyway-core`, `flyway-database-postgresql`) | Approved — plain SQL migrations matching the E/R model |
| **Testing** | JUnit 5, Mockito, Spring Security Test | Single command: `./mvnw test` |
| **Frontend** | HTML5, CSS3, Bootstrap 5, Vanilla JavaScript, Nginx | Separate app; **no React, Angular, or Vue** |
| **Database** | PostgreSQL 16 (official Docker image) | 5 tables only; persistent volume / PVC |
| **Containers** | Docker (multi-stage builds, non-root users), Docker Compose | Custom bridge network, named volume, healthchecks |
| **Orchestration** | Kubernetes (local cluster: **K3d** or **Minikube** on Ubuntu VM) | Deployments, StatefulSet/Deployment for DB, Services, ConfigMap, Secret, PV/PVC |
| **CI/CD** | GitHub Actions + GitHub Container Registry (`ghcr.io`) | Self-hosted runner on Ubuntu Server VM for Stage 3 local K8s deploy |
| **Virtualization** | VirtualBox + Ubuntu Server LTS (single VM) | Hosts Docker, Docker Compose, local K8s, and self-hosted runner |

---

## 3. Backend Layered Architecture

The backend follows a clean **Layered Architecture** organized into 5 top-level packages under `com.sharelab`:

```text
presentation  ──▶  application  ──▶  domain  ◀──  infrastructure
                                                      ▲
                         config (wires everything) ───┘
```

### Layer Responsibilities
1. **`presentation`**:
   - REST controllers (`*Controller`), request/response DTOs (`dto/request`, `dto/response`), Bean Validation annotations, and centralized exception handling (`GlobalExceptionHandler` returning consistent JSON error payloads).
   - **Rule:** Controllers never contain business logic or SQL/JPA queries, and never return JPA entities directly.
2. **`application`**:
   - Application services / use cases (`AuthService`, `OrganizationService`, `UserService`, `EquipmentService`, `ReservationService`, `CategoryService`).
   - Coordinates transactions (`@Transactional`), domain rules, ownership checks, and repository calls.
   - Depends only on `domain` models and `domain` repository interfaces (never on JPA/Hibernate internals).
3. **`domain`**:
   - Domain entities (`Organization`, `User`, `Category`, `Equipment`, `Reservation`), enums (`OrganizationType`, `UserRole`, `EquipmentCondition`, `EquipmentStatus`, `ReservationStatus`), domain search criteria (`EquipmentSearchCriteria`), domain exceptions, and **repository interfaces** (`OrganizationRepository`, `UserRepository`, `CategoryRepository`, `EquipmentRepository`, `ReservationRepository`).
   - Encapsulates state transitions via meaningful domain methods (e.g., `reservation.approve(admin, now)`, `reservation.reject(admin, now)`, `equipment.deactivate()`, `equipment.reactivate()`).
4. **`infrastructure`**:
   - Spring Data JPA repositories (`SpringData*Repository`), persistence adapters implementing `domain` repository interfaces (`Jpa*RepositoryAdapter`), and JPA Specifications (`EquipmentSpecifications`).
   - Persistence can be replaced without modifying `application` business logic.
5. **`config`**:
   - Spring Security configuration, password encoder (`BCryptPasswordEncoder`), stateless JWT filter/service (`JwtAuthenticationFilter`, `JwtService`), CORS config for local non-Docker dev, and `dev`-only demo data seeder (`DevDataSeeder`).

---

## 4. OOP, SOLID & Design Patterns

### 4.1. OOP & SOLID Highlights
- **Encapsulation:** Private fields, no blind setters for critical state transitions (`status`, `decidedBy`, `decidedAt`, `role`). Domain methods validate invariants before mutating state.
- **Composition over Inheritance:** Entities relate via composition (`Equipment` has a `Category` and `Organization`; `Reservation` has an `Equipment`, requester `User`, and decider `User`). Artificial inheritance hierarchies (e.g., `BasePerson` → `Member` / `Admin`) are intentionally avoided because `MEMBER` and `ORG_ADMIN` share the same data schema and differ only in permissions.
- **SOLID:** Focused single-responsibility services, constructor dependency injection everywhere, repository interfaces at the domain boundary (DIP), and composable search specifications (OCP).

### 4.2. Design Patterns (2 Genuine Implementations)

| Pattern | Problem Solved | Where Implemented | Key Classes / Interfaces |
| --- | --- | --- | --- |
| **Repository Pattern** | Decouples business logic from Spring Data JPA / Hibernate so persistence details don't leak into use cases and services are easily unit-tested with Mockito. | `domain.repository` + `infrastructure.persistence` | `EquipmentRepository`, `ReservationRepository`, `UserRepository`, `OrganizationRepository`, `CategoryRepository` & their `Jpa*RepositoryAdapter` implementations |
| **Specification Pattern** | Dynamically combines optional equipment search filters (name, category, organization, plus mandatory active-equipment & active-organization rules) without an explosion of repository query methods. | `infrastructure.persistence` | `EquipmentSearchCriteria` (domain), `EquipmentSpecifications` (`isActive()`, `hasActiveOrganization()`, `nameContains()`, `hasCategory()`, `hasOrganization()`) combined via `Specification.where(...).and(...)` |

---

## 5. Authentication Architecture (Approved: Option A — Stateless JWT)

- **Mechanism:** Signed stateless JWTs (HMAC-SHA256 via `jjwt`, secret injected from `JWT_SECRET` environment variable).
- **Frontend Auth Flow:** `POST /api/auth/login` validates email/password (BCrypt) and active status of both user and organization, returning a signed JWT + user profile. The frontend stores the JWT in `sessionStorage` and sends `Authorization: Bearer <token>` on every API request.
- **Backend Validation & Immediate Revocation:** On every authenticated request, `JwtAuthenticationFilter` verifies the JWT signature and expiration, then performs a database-backed check confirming that both `user.isActive == true` and `user.organization.isActive == true`. Deactivated users or organizations immediately lose access.
- **Authorization:** Spring Security enforces role rules (`@PreAuthorize("hasRole('ORG_ADMIN')")`), and application services enforce organization ownership (`target.getOrganization().getId().equals(currentUser.getOrganization().getId())`).
- **Actuator Exposure:** Only `/actuator/health` is exposed (for Docker Compose and Kubernetes probes); all other Actuator endpoints remain disabled.

---

## 6. Proposed Repository & Folder Structure

```text
11V_24_Stefan_Konev/
├── SPEC.md
├── ARCHITECTURE.md
├── ROADMAP.md
├── README.md
├── .gitignore
├── docker-compose.yml
├── .env.example
├── .github/
│   └── workflows/
│       └── ci-cd.yml
├── backend/
│   ├── Dockerfile
│   ├── .dockerignore
│   ├── pom.xml
│   ├── mvnw
│   ├── mvnw.cmd
│   ├── .mvn/
│   └── src/
│       ├── main/
│       │   ├── java/com/sharelab/
│       │   │   ├── ShareLabApplication.java
│       │   │   ├── config/
│       │   │   │   ├── SecurityConfig.java
│       │   │   │   ├── JwtService.java
│       │   │   │   ├── JwtAuthenticationFilter.java
│       │   │   │   └── DevDataSeeder.java
│       │   │   ├── domain/
│       │   │   │   ├── model/
│       │   │   │   │   ├── Organization.java
│       │   │   │   │   ├── User.java
│       │   │   │   │   ├── Category.java
│       │   │   │   │   ├── Equipment.java
│       │   │   │   │   ├── Reservation.java
│       │   │   │   │   ├── OrganizationType.java
│       │   │   │   │   ├── UserRole.java
│       │   │   │   │   ├── EquipmentCondition.java
│       │   │   │   │   ├── EquipmentStatus.java
│       │   │   │   │   ├── ReservationStatus.java
│       │   │   │   │   └── EquipmentSearchCriteria.java
│       │   │   │   ├── exception/
│       │   │   │   │   ├── DomainException.java
│       │   │   │   │   ├── ResourceNotFoundException.java
│       │   │   │   │   ├── BusinessRuleException.java
│       │   │   │   │   ├── ConflictException.java
│       │   │   │   │   └── ForbiddenOperationException.java
│       │   │   │   └── repository/
│       │   │   │       ├── OrganizationRepository.java
│       │   │   │       ├── UserRepository.java
│       │   │   │       ├── CategoryRepository.java
│       │   │   │       ├── EquipmentRepository.java
│       │   │   │       └── ReservationRepository.java
│       │   │   ├── application/
│       │   │   │   ├── AuthService.java
│       │   │   │   ├── OrganizationService.java
│       │   │   │   ├── UserService.java
│       │   │   │   ├── CategoryService.java
│       │   │   │   ├── EquipmentService.java
│       │   │   │   └── ReservationService.java
│       │   │   ├── infrastructure/
│       │   │   │   └── persistence/
│       │   │   │       ├── SpringDataOrganizationRepository.java
│       │   │   │       ├── SpringDataUserRepository.java
│       │   │   │       ├── SpringDataCategoryRepository.java
│       │   │   │       ├── SpringDataEquipmentRepository.java
│       │   │   │       ├── SpringDataReservationRepository.java
│       │   │   │       ├── JpaOrganizationRepositoryAdapter.java
│       │   │   │       ├── JpaUserRepositoryAdapter.java
│       │   │   │       ├── JpaCategoryRepositoryAdapter.java
│       │   │   │       ├── JpaEquipmentRepositoryAdapter.java
│       │   │   │       ├── JpaReservationRepositoryAdapter.java
│       │   │   │       └── EquipmentSpecifications.java
│       │   │   └── presentation/
│       │   │       ├── controller/
│       │   │       │   ├── AuthController.java
│       │   │       │   ├── OrganizationController.java
│       │   │       │   ├── UserController.java
│       │   │       │   ├── CategoryController.java
│       │   │       │   ├── EquipmentController.java
│       │   │       │   └── ReservationController.java
│       │   │       ├── dto/
│       │   │       │   ├── request/
│       │   │       │   └── response/
│       │   │       └── error/
│       │   │           ├── ApiErrorResponse.java
│       │   │           └── GlobalExceptionHandler.java
│       │   └── resources/
│       │       ├── application.yml
│       │       └── db/migration/
│       │           ├── V1__init_schema.sql
│       │           └── V2__seed_categories.sql
│       └── test/
│           └── java/com/sharelab/
│               ├── application/
│               │   ├── ReservationServiceTest.java
│               │   ├── EquipmentServiceTest.java
│               │   └── UserServiceTest.java
│               └── presentation/
│                   └── SecurityAuthorizationTest.java
├── frontend/
│   ├── Dockerfile
│   ├── .dockerignore
│   ├── nginx.conf
│   ├── index.html              # Login / entry
│   ├── dashboard.html
│   ├── equipment.html          # Listing + search & filters
│   ├── equipment-detail.html   # Details + reservation request form
│   ├── equipment-form.html     # Create / edit equipment
│   ├── my-reservations.html
│   ├── incoming-requests.html  # ORG_ADMIN approve/reject
│   ├── users.html              # ORG_ADMIN user management & member creation
│   ├── organization.html       # ORG_ADMIN organization profile
│   ├── css/
│   │   └── styles.css
│   └── js/
│       ├── api.js              # Centralized fetch wrapper + auth header + error handling
│       ├── auth.js             # Session/token helpers, role checks, navbar rendering
│       ├── login.js
│       ├── dashboard.js
│       ├── equipment.js
│       ├── equipment-detail.js
│       ├── equipment-form.js
│       ├── my-reservations.js
│       ├── incoming-requests.js
│       ├── users.js
│       └── organization.js
├── k8s/
│   ├── namespace.yaml
│   ├── configmap.yaml
│   ├── secret.example.yaml     # Template only — never commit real secrets
│   ├── postgres-pv-pvc.yaml
│   ├── postgres-statefulset.yaml
│   ├── postgres-service.yaml
│   ├── backend-deployment.yaml
│   ├── backend-service.yaml
│   ├── frontend-deployment.yaml
│   └── frontend-service.yaml
└── docs/
    └── virtualbox-ubuntu-setup.md
```

---

## 7. Exact Database Schema (PostgreSQL — 5 Tables Only)

### 7.1. Entity-Relationship Diagram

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

### 7.2. Flyway Migration `V1__init_schema.sql`

```sql
CREATE TABLE organizations (
    id            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    name          VARCHAR(150) NOT NULL,
    type          VARCHAR(20)  NOT NULL,
    address       VARCHAR(255) NOT NULL,
    contact_email VARCHAR(150) NOT NULL,
    phone         VARCHAR(30),
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT CURRENT_TIMESTAMP,
    is_active     BOOLEAN      NOT NULL DEFAULT TRUE,

    CONSTRAINT chk_organizations_type
        CHECK (type IN ('SCHOOL', 'UNIVERSITY', 'OTHER'))
);

CREATE TABLE users (
    id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    full_name       VARCHAR(150) NOT NULL,
    email           VARCHAR(150) NOT NULL UNIQUE,
    password_hash   VARCHAR(255) NOT NULL,
    role            VARCHAR(20)  NOT NULL,
    organization_id BIGINT       NOT NULL REFERENCES organizations(id),
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT CURRENT_TIMESTAMP,
    is_active       BOOLEAN      NOT NULL DEFAULT TRUE,

    CONSTRAINT chk_users_role
        CHECK (role IN ('MEMBER', 'ORG_ADMIN'))
);

-- Enforce at most one ORG_ADMIN per organization (MVP rule)
CREATE UNIQUE INDEX uq_users_one_org_admin_per_org
    ON users (organization_id)
    WHERE role = 'ORG_ADMIN';

CREATE INDEX idx_users_organization_id ON users (organization_id);

CREATE TABLE categories (
    id   BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    name VARCHAR(80) NOT NULL UNIQUE
);

CREATE TABLE equipment (
    id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    name            VARCHAR(150) NOT NULL,
    description     TEXT         NOT NULL,
    model           VARCHAR(100),
    condition       VARCHAR(20)  NOT NULL,
    category_id     BIGINT       NOT NULL REFERENCES categories(id),
    organization_id BIGINT       NOT NULL REFERENCES organizations(id),
    status          VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE',
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT chk_equipment_condition
        CHECK (condition IN ('NEW', 'VERY_GOOD', 'GOOD', 'FAIR')),
    CONSTRAINT chk_equipment_status
        CHECK (status IN ('ACTIVE', 'INACTIVE'))
);

CREATE INDEX idx_equipment_category_id     ON equipment (category_id);
CREATE INDEX idx_equipment_organization_id ON equipment (organization_id);
CREATE INDEX idx_equipment_status          ON equipment (status);

CREATE TABLE reservations (
    id                   BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    equipment_id         BIGINT      NOT NULL REFERENCES equipment(id),
    requested_by_user_id BIGINT      NOT NULL REFERENCES users(id),
    start_date           DATE        NOT NULL,
    end_date             DATE        NOT NULL,
    status               VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    created_at           TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    decided_by_user_id   BIGINT      REFERENCES users(id),
    decided_at           TIMESTAMPTZ,
    request_note         TEXT,

    CONSTRAINT chk_reservations_dates
        CHECK (end_date >= start_date),
    CONSTRAINT chk_reservations_status
        CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED')),
    CONSTRAINT chk_reservations_decision_fields
        CHECK (
            (status = 'PENDING' AND decided_by_user_id IS NULL AND decided_at IS NULL)
            OR
            (status IN ('APPROVED', 'REJECTED') AND decided_by_user_id IS NOT NULL AND decided_at IS NOT NULL)
        )
);

CREATE INDEX idx_reservations_equipment_status_dates
    ON reservations (equipment_id, status, start_date, end_date);
CREATE INDEX idx_reservations_requested_by
    ON reservations (requested_by_user_id);
```

### 7.3. Flyway Migration `V2__seed_categories.sql`

```sql
INSERT INTO categories (name) VALUES
    ('Laptops'),
    ('3D Printers'),
    ('Cameras'),
    ('Projectors'),
    ('Monitors'),
    ('Other');
```

---

## 8. REST API Design

Base path: `/api`

| Group | Method & Path | Access | Purpose |
| --- | --- | --- | --- |
| **Auth** | `POST /api/auth/login` | Public | Authenticate active user of active org; returns token + user info |
| | `GET /api/auth/me` | Authenticated | Return current authenticated user & org info |
| **Categories** | `GET /api/categories` | Authenticated | List the 6 predefined categories |
| **Organizations** | `GET /api/organizations` | Authenticated | List active organizations (for equipment filter dropdown) |
| | `GET /api/organizations/me` | `ORG_ADMIN` | View own organization profile |
| | `PUT /api/organizations/me` | `ORG_ADMIN` | Update own organization profile |
| **Users** | `GET /api/users` | `ORG_ADMIN` | List users belonging to own organization |
| | `POST /api/users` | `ORG_ADMIN` | Create a new `MEMBER` account in own organization |
| | `PATCH /api/users/{id}/deactivate` | `ORG_ADMIN` | Deactivate own org `MEMBER` (cannot target self or another org) |
| | `PATCH /api/users/{id}/reactivate` | `ORG_ADMIN` | Reactivate own org `MEMBER` (cannot target self or another org) |
| **Equipment** | `GET /api/equipment` | Authenticated | Search/filter active equipment (`?name=&categoryId=&organizationId=`) |
| | `GET /api/equipment/mine` | `ORG_ADMIN` | List all own organization's equipment (both `ACTIVE` and `INACTIVE`) |
| | `GET /api/equipment/{id}` | Authenticated | Get equipment details |
| | `POST /api/equipment` | `MEMBER`, `ORG_ADMIN` | Publish new equipment for own organization |
| | `PUT /api/equipment/{id}` | `ORG_ADMIN` | Edit own organization's equipment |
| | `PATCH /api/equipment/{id}/deactivate` | `ORG_ADMIN` | Deactivate own organization's equipment |
| | `PATCH /api/equipment/{id}/reactivate` | `ORG_ADMIN` | Reactivate own organization's equipment |
| **Reservations** | `POST /api/reservations` | `MEMBER`, `ORG_ADMIN` | Create a `PENDING` reservation request (for another org's equipment) |
| | `GET /api/reservations/my` | `MEMBER`, `ORG_ADMIN` | View requester's own reservation requests & history |
| | `GET /api/reservations/incoming` | `ORG_ADMIN` | View incoming requests (pending + history) for own org's equipment |
| | `POST /api/reservations/{id}/approve` | `ORG_ADMIN` | Approve a `PENDING` request (with pessimistic lock on equipment) |
| | `POST /api/reservations/{id}/reject` | `ORG_ADMIN` | Reject a `PENDING` request |
| **Health** | `GET /actuator/health` | Public | Spring Boot Actuator health check (only health endpoint exposed) |

---

## 9. Infrastructure & DevOps Architecture

### 9.1. Docker & Docker Compose
- **`backend/Dockerfile`:** Multi-stage build (`maven:3.9-eclipse-temurin-21-alpine` → `eclipse-temurin:21-jre-alpine`), non-root user (`appuser`), JVM memory limit friendly for VMs.
- **`frontend/Dockerfile`:** `nginx:1.27-alpine` serving static assets + custom `nginx.conf` proxying `/api/` → `http://backend:8080/api/`, running as non-root (`nginxinc/nginx-unprivileged` or non-root user on port `8080`).
- **`docker-compose.yml`:**
  - Services: `postgres` (`postgres:16-alpine`), `backend`, `frontend`.
  - Custom bridge network: `sharelab-net`.
  - Named persistent volume: `sharelab-pgdata` mounted to `/var/lib/postgresql/data`.
  - PostgreSQL port is **not** exposed publicly to the host by default (internal network only).
  - Healthchecks on `postgres` (`pg_isready`) and `backend` (`/actuator/health`) with `depends_on: condition: service_healthy`.
  - All credentials loaded from `.env` (gitignored), with `.env.example` committed.

### 9.2. Kubernetes (Local Cluster on Ubuntu VM)
- **Recommended Cluster:** **K3d** (lightweight K3s inside Docker) or **Minikube** — K3d uses significantly less RAM/CPU on a VirtualBox VM and integrates seamlessly with Docker.
- **Resources (`k8s/`):**
  - `Namespace`: `sharelab`
  - `ConfigMap`: `sharelab-config` (DB host/port/name, Spring profile, non-sensitive settings)
  - `Secret`: `sharelab-secret` (DB user/password, JWT secret — created outside Git; only `secret.example.yaml` committed)
  - `PersistentVolume` + `PersistentVolumeClaim`: `postgres-pv` / `postgres-pvc` (hostPath/local-path storage so data survives Pod restarts)
  - `StatefulSet` (or justified single-replica `Deployment` with `Recreate` strategy): `postgres` + internal `ClusterIP` Service `postgres`
  - `Deployment` + `ClusterIP` Service: `backend` (with readiness/liveness probes)
  - `Deployment` + `NodePort` Service (e.g., port `30080`): `frontend` (Nginx proxies `/api/` to `http://backend:8080/api/`, so one NodePort exposes the entire app cleanly to the host browser)

### 9.3. CI/CD Pipeline (GitHub Actions + GHCR)
- **Trigger:** Push to `main` (and PRs run Stage 1).
- **Stage 1 — Build & Test (`ubuntu-latest`):** Checkout → Setup Java 21 → `./mvnw test` → basic frontend syntax/HTML check. Stops pipeline on failure.
- **Stage 2 — Containerize & Push (`ubuntu-latest`):** Log in to `ghcr.io` → build & push `backend` and `frontend` Docker images tagged with `${{ github.sha }}` (and `latest` optionally, never *only* `latest`).
- **Stage 3 — Deploy to Kubernetes (`self-hosted` runner on Ubuntu Server VM):** Pulls/applies manifests, updates Deployment images to `ghcr.io/<owner>/sharelab-backend:${{ github.sha }}` and `sharelab-frontend:${{ github.sha }}`, runs `kubectl rollout status`, and verifies pod readiness.

### 9.4. VirtualBox & Ubuntu Server VM
- **Single VM:** Ubuntu Server 24.04 LTS.
- **Recommended VM Specs:** 2–4 vCPUs, 4–6 GB RAM (minimum 4 GB), 30 GB disk, Bridged or NAT with Port Forwarding (`22` SSH, `8080` Docker Compose, `30080` Kubernetes NodePort).
- **Installed on VM:** Docker Engine, Docker Compose plugin, `kubectl`, local Kubernetes cluster (K3d/Minikube), and the GitHub Actions self-hosted runner service.
