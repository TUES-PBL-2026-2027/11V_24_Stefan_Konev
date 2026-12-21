# ShareLab — Project Specification (`SPEC.md`)

> **Status:** Approved (aligned with the submitted project proposal and E/R database design).  
> **Rule:** No feature, table, or role may be added or altered without explicit student approval.

---

## 1. Project Overview

**ShareLab** is a web platform that enables educational institutions (schools, universities, and other educational organizations) to share unused physical equipment with one another through structured temporary reservations.

### 1.1. Problem & Solution
- **Problem:** Many educational institutions own equipment (laptops, 3D printers, cameras, projectors, monitors, etc.) that sits idle, while other institutions need that equipment temporarily but lack the budget to buy it.
- **Solution:** ShareLab allows institutions to publish available physical devices, search/filter offerings from other institutions, submit date-range reservation requests, and approve or reject incoming requests.

### 1.2. Explicit Scope Boundaries (MVP)
ShareLab is **not** an e-commerce store. The following are explicitly **out of scope** for MVP:
- Sales, payments, pricing, or commercial transactions.
- Public self-registration where users pick their own organization or role.
- `PLATFORM_ADMIN` role.
- User-created equipment categories.
- Equipment `quantity` field (every physical device is one record).
- Separate `is_available` boolean on equipment.
- Equipment image uploads.
- Reservation cancellation or deletion (`CANCELLED` and `COMPLETED` statuses are forbidden).
- Separate reservation history, notifications, or equipment quantity tables.
- Microservices or external search engines.
- Frontend frameworks (React, Angular, Vue).

---

## 2. Actors, Roles & Permissions

There are **exactly two roles**: `MEMBER` and `ORG_ADMIN`.  
Every user belongs to **exactly one organization**. Each active organization has **at most one `ORG_ADMIN`** (enforced at the database level via a partial unique index).

### 2.1. Permission Matrix

| Capability | `MEMBER` | `ORG_ADMIN` | Notes |
| --- | :---: | :---: | --- |
| Log in (if user & org are active) | Yes | Yes | Blocked if user or org is inactive |
| Browse, search, and filter active equipment | Yes | Yes | Only `ACTIVE` equipment of active orgs |
| View equipment details | Yes | Yes | — |
| Publish new equipment for own organization | Yes | Yes | Ownership auto-assigned to user's org |
| Edit own organization's equipment | No | Yes | Strictly scoped to own org |
| Deactivate / reactivate own organization's equipment | No | Yes | No physical deletion |
| Create reservation request (for *other* orgs' equipment) | Yes | Yes | Cannot reserve own org's equipment |
| View own reservation requests & history | Yes | Yes | — |
| View incoming reservation requests for own org's equipment | No | Yes | Strictly scoped to own org |
| Approve / reject incoming reservation requests | No | Yes | Strictly scoped to own org |
| Create `MEMBER` accounts for own organization | No | Yes | Cannot create `ORG_ADMIN` |
| View, deactivate, and reactivate own organization's `MEMBER` users | No | Yes | Scoped to own org `MEMBER`s only; cannot deactivate/reactivate self |
| View and edit own organization's profile | No | Yes | Strictly scoped to own org |

### 2.2. Hard Security Invariants
- No user can change their own role via any API request.
- No user can manage equipment or decide reservations belonging to another organization.
- No inactive user—and no user belonging to an inactive organization—can log in or access any protected endpoint.
- Hiding buttons in the frontend is **not** security; the Java backend must independently enforce every permission and ownership check.

---

## 3. Functional Requirements & Business Rules

### 3.1. Organizations
- **Types:** `SCHOOL`, `UNIVERSITY`, `OTHER`.
- **Onboarding:** Organizations and their initial `ORG_ADMIN` are created beforehand through a controlled setup/onboarding process—never via unrestricted public registration.
- **Profile Management:** An `ORG_ADMIN` can view and edit their own organization's profile (`name`, `type`, `address`, `contact_email`, `phone`).
- **Deactivation (No Physical Delete):**
  - Organizations with related records are never physically deleted; they are deactivated (`is_active = false`).
  - Users of an inactive organization cannot log in or access protected functionality.
  - Equipment belonging to an inactive organization must not appear in public listings and must not be offered for new reservations.

### 3.2. Users & Controlled Account Creation
- **Fields:** `full_name`, `email` (globally unique), `password_hash` (never plaintext; BCrypt), `role` (`MEMBER` | `ORG_ADMIN`), `organization_id`, `created_at`, `is_active`.
- **Account Creation & Lifecycle:**
  - Initial `ORG_ADMIN` is provisioned during controlled organization onboarding (for local/dev demos, seeded via `DevDataSeeder` strictly under the `dev` profile — never in production).
  - `ORG_ADMIN` creates `MEMBER` accounts for their own organization only. There is no public registration page or unrestricted `/register` endpoint.
  - `ORG_ADMIN` can deactivate and reactivate `MEMBER` accounts belonging to their own organization, and must **never** be able to deactivate or reactivate themselves through these endpoints.
  - A `MEMBER` cannot create accounts or assign themselves `ORG_ADMIN`.
  - At most one `ORG_ADMIN` per organization is allowed in MVP.

### 3.3. Categories
- **Predefined, seeded, read-only list** (users cannot create, edit, or delete categories):
  1. `Laptops`
  2. `3D Printers`
  3. `Cameras`
  4. `Projectors`
  5. `Monitors`
  6. `Other`

### 3.4. Equipment Management
- **Physical Device Model:** Each physical device is a separate `equipment` record (e.g., 5 laptops = 5 records). No `quantity` column.
- **Availability Model:** No `is_available` column. Availability for a date range is determined dynamically by approved reservations overlapping that range and the equipment/organization active status.
- **Condition Values:** `NEW`, `VERY_GOOD`, `GOOD`, `FAIR`.
- **Status Values:** `ACTIVE`, `INACTIVE`.
- **Permissions:**
  - Both `MEMBER` and `ORG_ADMIN` can publish new equipment for their own organization (starts as `ACTIVE`).
  - Only `ORG_ADMIN` of the owning organization can edit, deactivate, or reactivate equipment.
  - `MEMBER` cannot edit or deactivate equipment after publishing it.
- **Deactivation Behavior (No Physical Delete):**
  - Equipment records are never physically deleted.
  - Setting status to `INACTIVE`:
    - Hides the equipment from active listings/search.
    - Blocks new reservation requests.
    - Preserves all existing reservation records.
    - Existing `PENDING` requests remain in the database and **cannot be approved** while the equipment is `INACTIVE`.
    - Existing `APPROVED` reservations remain preserved.

### 3.5. Search & Filtering
- Users can search and filter equipment by:
  - **Name** (case-insensitive partial match),
  - **Category** (`category_id`),
  - **Institution / Organization** (`organization_id`).
- All filters are optional and **combinable** (e.g., name `"Laptop"` + category `Laptops` + specific institution).
- Only `ACTIVE` equipment belonging to **active** (`is_active = true`) organizations appears in the equipment listing.
- Equipment, categories, and organization listing endpoints **require authentication** (not publicly accessible).
- Implemented using PostgreSQL + Spring Data JPA (**Specification Pattern**), with no external search engine.

### 3.6. Reservations (Core Domain Workflow)
All reservation rules must be enforced in the Java backend.

#### Statuses
Exactly three statuses: `PENDING`, `APPROVED`, `REJECTED`.  
No `CANCELLED` or `COMPLETED` status. Completed approved reservations are identified by `end_date < today`.

#### Inclusive Date Rules & Overlap Formula
- Date ranges are **inclusive** of both `start_date` and `end_date` (PostgreSQL `DATE`).
- `start_date` cannot be in the past (`start_date >= today`, validated in backend business logic).
- `end_date` cannot be before `start_date` (`end_date >= start_date`, validated in backend + DB `CHECK` constraint).
- One-day reservations (`start_date = end_date`) are valid.
- **Standard Overlap Formula:** Two reservations overlap if and only if:
  ```text
  newStart <= existingEnd AND newEnd >= existingStart
  ```

#### Creating a Reservation Request (All 9 Checks Must Pass)
1. Requester is authenticated.
2. Requester is active (`user.is_active = true`).
3. Requester's organization is active (`requesterOrg.is_active = true`).
4. Target equipment exists.
5. Target equipment is `ACTIVE` (and its owning organization is active).
6. Target equipment does **not** belong to the requester's own organization.
7. `start_date` is not in the past (`start_date >= LocalDate.now()`).
8. `end_date >= start_date`.
9. The same user does **not** already have an overlapping `PENDING` request for the same equipment.

- If all checks pass, create reservation with:
  - `status = PENDING`
  - `decided_by_user_id = NULL`
  - `decided_at = NULL`
  - optional `request_note`
- **Overlapping `PENDING` Requests:**
  - *Different* users **are allowed** to submit overlapping `PENDING` requests for the same equipment.
  - The *same* user **is allowed** to submit non-overlapping `PENDING` requests for the same equipment, but **cannot** submit overlapping `PENDING` requests for the same equipment.

#### Approving a Reservation
Only the `ORG_ADMIN` of the equipment-owning organization can approve. Before approving, verify:
1. Acting user is an active `ORG_ADMIN` belonging to the equipment's owning organization.
2. Equipment's owning organization is active (`owningOrg.is_active = true`).
3. Equipment is still `ACTIVE`.
4. Requesting user is still active (`requester.is_active = true`) and requester's organization is still active (`requesterOrg.is_active = true`).
5. Reservation is currently `PENDING`.
6. No other `APPROVED` reservation for the same equipment overlaps `[start_date, end_date]` using the overlap formula.

- **Concurrency Protection:** Approval runs inside a database transaction with **pessimistic write locking** (`SELECT ... FOR UPDATE`) on the target `equipment` record so concurrent approval attempts cannot approve two overlapping reservations.
- **On Conflict:** Do not approve; keep status `PENDING`; return HTTP `409 Conflict` with a clear message.
- **On Success:** Set `status = APPROVED`, `decided_by_user_id = admin.id`, `decided_at = now`.

#### Rejecting a Reservation
Only the `ORG_ADMIN` of the equipment-owning organization can reject a `PENDING` reservation:
- Verify acting user is an active `ORG_ADMIN` of the equipment-owning organization (and owning org is active).
- Verify reservation is currently `PENDING`.
- **Note:** An `ORG_ADMIN` **may** reject a `PENDING` request even when the target equipment is `INACTIVE` (however, `INACTIVE` equipment can never have a `PENDING` request approved).
- Set `status = REJECTED`, `decided_by_user_id = admin.id`, `decided_at = now`.

#### Decision Field Invariants
- When `status = PENDING`: `decided_by_user_id IS NULL` AND `decided_at IS NULL`.
- When `status IN (APPROVED, REJECTED)`: `decided_by_user_id IS NOT NULL` AND `decided_at IS NOT NULL`.

#### Reservation History & No Cancellation
- Users cannot cancel or delete reservations in MVP.
- All records remain permanently in `reservations`; history is queried directly from `reservations`.
- Regular users view their own requests and statuses ("My Reservations").
- `ORG_ADMIN` views all incoming requests (pending + historical) for equipment owned by their organization.

---

## 4. Frontend Views & UX Requirements

Built strictly with **HTML5, CSS3, Bootstrap 5, and Vanilla JavaScript**, communicating exclusively with the backend REST API (never hardcoded fake data).

### Required Views
1. **Login** — authenticate with email & password.
2. **Controlled User Creation** — merged into `users.html` (View 11: User Management); `ORG_ADMIN` creates `MEMBER` accounts for their organization. No public registration page or `/register` endpoint.
3. **Dashboard** — role-aware overview (quick links, summary counts of equipment / reservations).
4. **Equipment Listing** — searchable, filterable catalog (name, category, institution) of active equipment from active orgs.
5. **Equipment Details** — full specs, condition, owning org, existing approved date ranges (optional helpful info), and reservation trigger.
6. **Create Equipment** — publish a new physical device for the user's organization.
7. **Edit Equipment** — (`ORG_ADMIN` only) update details, deactivate, or reactivate own org's equipment.
8. **Reservation Request** — date-range picker (`start_date`, `end_date`) + optional `request_note` with client-side & server-side validation feedback.
9. **My Reservations** — requester's own `PENDING`, `APPROVED` (upcoming/active/completed), and `REJECTED` requests.
10. **Incoming Reservation Requests** — (`ORG_ADMIN` only) requests for own org's equipment with Approve / Reject actions + confirmation dialogs.
11. **User Management** — (`ORG_ADMIN` only) list organization members, create new `MEMBER` accounts, and deactivate/reactivate own org's `MEMBER` accounts (never self).
12. **Organization Profile** — (`ORG_ADMIN` only) view and edit own organization's details.

### UX Standards
- Responsive Bootstrap 5 layout with clear role-aware navigation.
- Visible color-coded status badges (`PENDING`, `APPROVED`, `REJECTED`, `ACTIVE`, `INACTIVE`).
- Clear inline validation messages, success/error alerts, and confirmation prompts for important actions (approve, reject, deactivate).
- Hide UI actions the logged-in user is not authorized to perform.

---

## 5. Edge Cases & Negative Scenarios

| Area | Edge Case | Expected Backend Behavior |
| --- | --- | --- |
| Auth | Inactive user attempts login or API call | Reject (`401`/`403`) |
| Auth | Active user of an inactive organization attempts login or API call | Reject (`401`/`403`) |
| Auth | `MEMBER` tries to pass `role=ORG_ADMIN` or escalate role | Reject (`400`/`403`), ignore/forbid role escalation |
| Equipment | `MEMBER` attempts to edit, deactivate, or reactivate equipment | Reject (`403 Forbidden`) |
| Equipment | `ORG_ADMIN` attempts to edit/deactivate another org's equipment | Reject (`403 Forbidden`) |
| Equipment | Inactive org's active equipment in search results | Excluded from public listing and cannot be reserved |
| Reservations | `start_date` in the past | Reject (`400 Bad Request`) |
| Reservations | `end_date < start_date` | Reject (`400 Bad Request`) + DB `CHECK` constraint |
| Reservations | `start_date == end_date` (1-day reservation) | Allowed (`201 Created`) |
| Reservations | Requester requests own organization's equipment | Reject (`400`/`403`) |
| Reservations | Requester requests `INACTIVE` equipment | Reject (`400`/`409`) |
| Reservations | Same user creates overlapping `PENDING` request for same device | Reject (`409 Conflict`) |
| Reservations | Same user creates non-overlapping `PENDING` request for same device | Allowed (`201 Created`) |
| Reservations | Different users create overlapping `PENDING` requests for same device | Allowed (`201 Created`) |
| Reservations | Adjacent boundary dates (e.g., Mar 15–20 and Mar 20–25) | Overlap on Mar 20 (`20 <= 20 AND 25 >= 15`) → Conflict |
| Reservations | Non-adjacent dates (e.g., Mar 15–20 and Mar 21–25) | No overlap → Allowed |
| Reservations | `ORG_ADMIN` approves when overlapping `APPROVED` reservation exists | Reject (`409 Conflict`), keep `PENDING` |
| Reservations | `ORG_ADMIN` approves while equipment is `INACTIVE` | Reject (`409 Conflict`), keep `PENDING` |
| Reservations | `ORG_ADMIN` rejects a `PENDING` request while equipment is `INACTIVE` | Allowed (`200 OK`), sets `REJECTED` + decision fields |
| Reservations | `ORG_ADMIN` approves when requester or requester's org is inactive | Reject (`409 Conflict`), keep `PENDING` |
| Reservations | `ORG_ADMIN` tries to decide an already `APPROVED` or `REJECTED` reservation | Reject (`409 Conflict`) |
| Reservations | `ORG_ADMIN` of Org B tries to decide a reservation for Org A's equipment | Reject (`403 Forbidden`) |
| Reservations | Two concurrent approvals for overlapping `PENDING` requests | Serialized via pessimistic lock; first succeeds, second gets `409 Conflict` |

---

## 6. Mandatory Testing Requirements

Framework: **JUnit 5 + Mockito**. Executable via one documented command (`./mvnw test`).

### 6.1. Reservation Tests
- Valid reservation creation (`PENDING`, null decision fields).
- Start date in the past → rejected.
- End date before start date → rejected.
- One-day reservation (`start_date == end_date`) → accepted.
- Request for inactive equipment → rejected.
- Request by inactive user (and inactive organization) → rejected.
- Request for own organization's equipment → rejected.
- Overlapping `PENDING` request by same user → rejected.
- Overlapping `PENDING` requests by different users → accepted.
- Successful approval (sets `APPROVED`, `decided_by_user_id`, `decided_at`).
- Successful rejection (sets `REJECTED`, `decided_by_user_id`, `decided_at`).
- Approval conflicting with existing `APPROVED` reservation → rejected, remains `PENDING`.
- Decision attempted by admin from wrong organization → rejected.
- Approval attempted on `INACTIVE` equipment → rejected.
- Decision field invariants verified.

### 6.2. Equipment Tests
- Equipment creation (by `MEMBER` and `ORG_ADMIN`).
- Equipment editing by `ORG_ADMIN` (own org) → succeeds.
- Equipment editing by `MEMBER` → rejected.
- Equipment deactivation & reactivation by `ORG_ADMIN`.
- Search & filtering (name, category, organization, combined, active-only).
- Cross-organization ownership restrictions → rejected.

### 6.3. Security Tests
- Authorized access with correct role → succeeds.
- Unauthorized access with wrong role → denied (`403`).
- Cross-organization equipment / reservation access → denied (`403`).
- Inactive user / inactive organization access → denied (`401`/`403`).
- Role escalation attempts → denied.

---

## 7. Assessment Criteria Summary

### Subject 1: Software Development (100 pts)
- Architecture & Structure (20 pts)
- Design Principles / OOP / SOLID (15 pts)
- Design Patterns — at least 2 real, documented patterns (15 pts)
- Clean Code (20 pts)
- Testing (10 pts)
- Git & Documentation (10 pts)
- Defence (10 pts)

### Subject 2: Virtualization & Cloud Technologies (100 pts)
- Docker & Docker Compose (25 pts)
- Local Kubernetes Cluster & Manifests (25 pts)
- Automated 3-Stage CI/CD Pipeline (25 pts)
- Defence & Live Demonstration on VirtualBox Ubuntu Server VM (25 pts)
