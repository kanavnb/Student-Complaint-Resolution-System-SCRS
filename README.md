# Student Complaint Resolution System (SCRS)

[![CI](https://github.com/kanavnb/Student-Complaint-Resolution-System-SCRS/actions/workflows/ci.yml/badge.svg)](https://github.com/kanavnb/Student-Complaint-Resolution-System-SCRS/actions/workflows/ci.yml)

Web system for Ala-Too International University where students submit complaints (academic, facility,
administration, IT), staff resolve them through a controlled workflow, and students confirm and rate the result.

**Stack:** Java 21 · Spring Boot 3.5 · Spring Security + JWT · Spring Data JPA / Hibernate · PostgreSQL ·
springdoc OpenAPI · JUnit 5 + MockMvc · Docker Compose · GitHub Actions · vanilla JS frontend

## Run it

```bash
docker compose up --build
```

Then open:

- App: http://localhost:8080
- API docs (Swagger UI): http://localhost:8080/swagger-ui.html

Demo accounts (created only when `SEED_DEMO_USERS=true`, which `docker-compose.yml` sets). All use the password `password123`:

| Role | Email |
|---|---|
| Student | student@alatoo.edu.kg |
| Staff | staff@alatoo.edu.kg |
| Admin | admin@alatoo.edu.kg |

Run the tests (in-memory H2, no database needed):

```bash
./mvnw test
```

## Complaint workflow

```
NEW ──assign──▶ ASSIGNED ──start──▶ IN_PROGRESS ──resolve──▶ RESOLUTION_ANNOUNCED ──accept──▶ CONFIRMED_BY_STUDENT ──close──▶ CLOSED
                                         ▲                            │
                                         └────────reject──────────────┘
```

- The allowed transitions live in one place: `ComplaintStatus.canTransitionTo`. Each action is its own endpoint
  (`/assign`, `/start`, `/resolve`, `/confirm`, `/close`), so the client never sets a status directly.
- If the student doesn't pick a department, the complaint is **routed automatically** by its type.
- Every transition is written to a **status history** with who changed it and why.
- Resolved complaints appear in a **public list without the author's name**, where students rate the resolution
  from 1 to 5. Each student gets one vote per complaint, and voting again updates it.

## Roles and access rules

| Action | Student | Staff | Admin |
|---|---|---|---|
| Submit, edit while NEW | own | – | – |
| View | own and resolved (anonymized) | all | all |
| Assign / reassign | – | ✓ | ✓ |
| Start work, announce resolution | – | if assigned | ✓ |
| Accept / reject resolution | own | – | – |
| Close | – | ✓ | ✓ |
| Delete | own, while NEW | – | ✓ |
| Attachments | own complaint | ✓ | ✓ |
| Manage users' roles and departments | – | – | ✓ |

Self-registration always creates a **STUDENT**. Staff and admins are promoted by an admin
(`PATCH /api/admin/users/{id}/role`).

## API overview

| Method | Path | Description |
|---|---|---|
| POST | `/api/auth/register`, `/api/auth/login` | Returns a JWT |
| GET | `/api/users/me` | Current user |
| GET | `/api/complaints?status=&type=&assignedToMe=&page=&size=` | Paged list (own for students, all for staff) |
| GET | `/api/complaints/public` | Resolved complaints, anonymized |
| GET | `/api/complaints/stats` | Counts by status (staff) |
| POST | `/api/complaints` | Submit |
| GET / PUT / DELETE | `/api/complaints/{id}` | Details with history, files and rating / edit / delete |
| POST | `/api/complaints/{id}/assign`, `/start`, `/resolve`, `/confirm`, `/close` | Workflow |
| PUT / DELETE | `/api/complaints/{id}/vote` | Rate 1–5 / remove rating |
| POST / GET | `/api/complaints/{id}/files` | Upload (JPG, PNG, GIF, PDF, TXT, DOC, DOCX, ≤10 MB, ≤5 per complaint) / list |
| GET / DELETE | `/api/complaints/{id}/files/{fileId}` | Download / delete |
| GET | `/api/departments`, `/api/users/staff` | Lookups for forms |
| * | `/api/admin/users`, `/api/admin/departments` | Admin only |

Errors use the RFC 7807 `ProblemDetail` format. Validation errors list each field under `errors`.

## Design notes

- **Layers:** controller → service → repository. Controllers only map HTTP and services hold every business rule
  and permission check. Entities never leave the service layer, and responses are Java `record` DTOs, so password
  hashes and lazy relations are never serialized.
- **Security:** stateless JWT (HS256). The user's role is read from the database on each request, not from
  the token, so a role change applies immediately. BCrypt password hashing. The secret comes from `JWT_SECRET`.
- **Queries:** list screens use one JPQL query with optional filters, plus `@EntityGraph` to avoid N+1 queries.
  `open-in-view` is disabled.
- **Files:** stored on disk under random UUID names (no user input in paths), with type and size checks.
  If the database transaction rolls back, the file on disk is deleted too.
- **Tests:** an integration test suite covers the full lifecycle, access control between students, role
  escalation on registration, validation, rating and file permissions. Unit tests cover the transition rules.

## Configuration

| Variable | Default | Purpose |
|---|---|---|
| `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | local `scrs` database | PostgreSQL connection |
| `JWT_SECRET` | dev-only value | Base64, ≥ 32 bytes. Generate with `openssl rand -base64 48` |
| `JWT_TTL` | `24h` | Token lifetime |
| `UPLOAD_DIR` | `uploads` | Attachment storage |
| `SEED_DEMO_USERS` | `false` | Create the three demo accounts |

## Project structure

```
src/main/java/kg/alatoo/scrs
├── config/       security, OpenAPI, demo data seeding
├── security/     JWT service and request filter
├── controller/   REST endpoints
├── service/      business rules and permissions
├── repository/   Spring Data JPA
├── entity/       JPA entities, workflow enum
├── dto/          request/response records
└── exception/    ApiException and the global handler
src/main/resources/static   frontend (HTML, CSS, JS)
```
