# Documentation

Detailed reference for the Task Manager API: what was built, the full API contract, and the reasoning behind key decisions.

For step-by-step instructions to clone, run, and test the app, see [`README.md`](./README.md) — this file is reference material, not a setup guide.

## Table of Contents

- [What Was Built](#what-was-built)
- [Authentication](#authentication)
- [API Reference](#api-reference)
- [Error Responses](#error-responses)
- [Design Decisions](#design-decisions)
- [Assumptions](#assumptions)
- [Testing Approach](#testing-approach)
- [References & Acknowledgments](#references--acknowledgments)

## What Was Built

A task management REST API meeting the full case study specification:

- All 6 required endpoints (`GET /tasks`, `GET /tasks/{id}`, `POST /tasks`, `PUT /tasks/{id}`, `DELETE /tasks/{id}`, `PATCH /tasks/{id}/complete`)
- The required task fields (id, title, description, due date, status, created/updated timestamps)
- Input validation with field-level error messages
- Centralized error handling with appropriate HTTP status codes throughout
- 23 automated tests (unit + integration), well beyond the "at least one" requirement
- **Bonus:** full JWT-based authentication and authorization, with tasks scoped per-user — going beyond the "basic authentication" the case study asked for as a minimum

## Authentication

Every `/tasks/**` endpoint requires a JWT, obtained via the two `/auth` endpoints below.

| Step | Endpoint | Result |
|---|---|---|
| 1. Register | `POST /auth/register` | Creates the user account |
| 2. Log in | `POST /auth/login` | Returns a JWT |
| 3. Use the token | Any `/tasks/**` request | Add header `Authorization: Bearer <token>` |

Tokens are signed with HMAC (HS256) using a secret provided via environment variable (see README), and expire after the configured duration (default 1 hour in local dev). A missing, expired, or malformed token on a protected endpoint returns a clean 401 JSON body rather than a stack trace or a bare, unexplained status code.

For a worked example with exact request/response bodies, see the [manual testing section of the README](./README.md#4b-manual-testing-using-postman).

## API Reference

### Auth endpoints

| Method | Path | Request body | Success | Failure |
|---|---|---|---|---|
| POST | `/auth/register` | `{name, email, password}` | 201 | 409 if email already registered |
| POST | `/auth/login` | `{email, password}` | 200 + token | 401 if credentials are wrong |

### Task endpoints

All require header `Authorization: Bearer <token>`. Every operation is scoped to the authenticated user — no request can read or modify another user's tasks.

| Method | Path | Request body | Success |
|---|---|---|---|
| GET | `/tasks` | — | 200, array of tasks |
| GET | `/tasks/{id}` | — | 200, single task |
| POST | `/tasks` | `{title, description, dueDate, status?}` | 201, created task |
| PUT | `/tasks/{id}` | `{title, description, dueDate, status}` | 200, updated task |
| PATCH | `/tasks/{id}/complete` | — (no body) | 200, task with status `COMPLETED` |
| DELETE | `/tasks/{id}` | — | 204, empty body |

### Task field reference

| Field | Type | Required on POST | Required on PUT | Notes |
|---|---|---|---|---|
| `title` | string | Yes | Yes | Must not be blank |
| `description` | string | No | Yes | |
| `dueDate` | ISO-8601 timestamp | Yes | Yes | Must not be in the past |
| `status` | enum | No (defaults to `PENDING`) | Yes | One of `PENDING`, `IN_PROGRESS`, `COMPLETED` — **case-sensitive, uppercase** |

### Task response shape

```json
{
  "id": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
  "title": "Write Q3 report",
  "description": "Compile sales figures for leadership review",
  "dueDate": "2026-08-01T17:00:00",
  "status": "PENDING",
  "createdAt": "2026-07-05T10:15:30",
  "updatedAt": "2026-07-05T10:15:30"
}
```

## Error Responses

| Status | Trigger |
|---|---|
| 400 | Validation failure — blank title, missing/past-dated `dueDate`, malformed JSON, invalid `status` value, non-UUID path parameter |
| 401 | Missing, expired, or invalid JWT; or wrong login credentials |
| 404 | Task doesn't exist, or exists but belongs to a different user |
| 409 | Registration attempted with an email already in use |

**Validation error shape** (field → message map):
```json
{
  "title": "title must not be blank",
  "dueDate": "dueDate is required"
}
```

**Auth error shape** (missing/expired token):
```json
{
  "status": 401,
  "error": "Unauthorized",
  "message": "Authentication is required or the provided token is invalid/expired"
}
```

**Invalid enum value:**
```
Invalid value for 'status': 'not_a_real_status'. Allowed values: [PENDING, IN_PROGRESS, COMPLETED]
```

## Design Decisions

**Task ownership and 404-not-403.** Every task belongs to exactly one user. Lookups query by id *and* the authenticated user together, so a task that exists but belongs to someone else returns 404 — not 403. This is deliberate: a 403 confirms the resource exists but access is denied, which leaks information to an attacker probing ids. A 404 gives nothing away.

**Resolving the current user from the JWT, not the request.** The JWT filter puts the token's subject (the user's email) into Spring Security's context on every request. The service layer resolves that back to the domain `User` in one shared method, rather than ever trusting a user-supplied id from a request body or path parameter for authorization decisions.

**UUIDs instead of sequential integers.** Task and user ids are database-generated UUIDs. This avoids exposing how many users or tasks exist (a sequential id leaks that information trivially) and avoids collision issues if the data store were later sharded or migrated.

**`dueDate` as a full timestamp, not a bare date.** The case study specifies `due_date (date)`, but a `LocalDateTime` was used to support time-of-day precision, which seems more realistic for a task manager (e.g., "due at 5pm" vs. just "due sometime that day") and keeps the door open for reminder features later without a breaking schema change.

**Different validation rules for create vs. update.** `POST /tasks` treats `status` as optional, defaulting to `PENDING` — a brand-new task can't reasonably start out already completed. `PUT /tasks/{id}` requires all four editable fields, since PUT semantically means a full replacement of the resource's editable state, not a partial patch.

**`PATCH /tasks/{id}/complete` takes no body.** Marking a task complete is a single, unambiguous state transition. Modeling it as a body-less PATCH keeps the intent explicit and avoids the ambiguity of a generic partial-update endpoint.

**H2 in file mode, not pure in-memory.** The case study permits either. File mode was chosen so data survives an application restart during manual testing and demoing, without needing a separately provisioned database. The database file lives outside version control and starts empty on a fresh clone, so this doesn't compromise the "simple to run" goal.

**Passwords hashed with BCrypt.** Plaintext passwords are never persisted or logged; `BCryptPasswordEncoder` is used for both registration and login comparison.

**JWT secret and expiration are environment variables, not hardcoded config.** This keeps the signing secret out of source control — a real security requirement, not just a nicety, even for a case study.

**JWT over HTTP Basic Auth for the bonus.** The case study's bonus asks for "basic authentication." This implementation goes further with full JWT-based stateless auth, since it's the more realistic choice for a production REST API and better demonstrates security-relevant engineering (token expiry, signing, a proper auth filter chain, and centralized 401 handling) than HTTP Basic would.

**Enum values are case-sensitive and uppercase.** Rather than adding custom Jackson deserialization to accept lowercase input, the API mirrors the Java enum constants directly (`PENDING`, `IN_PROGRESS`, `COMPLETED`). This keeps the API contract and the domain model in exact, unambiguous alignment.

## Assumptions

- A task belongs to exactly one user; there's no team/shared-task concept in this version.
- `due_date` is interpreted as a timestamp rather than a bare calendar date (see Design Decisions above).
- The bonus authentication requirement is satisfied by JWT rather than HTTP Basic Auth, as a stronger and more production-realistic alternative.
- No pagination was implemented for `GET /tasks`, since the case study doesn't call for it and the scope is a single user's task list, not a system-wide listing.
- Task descriptions are optional at the validation layer beyond a max-length check; the case study doesn't specify description as required.

## Testing Approach

23 tests across three files:

| File | Type | Covers |
|---|---|---|
| `TaskServiceTest` | Unit (Mockito) | Business logic in isolation — marking a task complete, defaulting status to `PENDING` on create, confirming a task lookup scoped to the wrong user fails correctly. Repository layer is mocked, so these run fast without touching a database. |
| `TaskControllerIntegrationTest` | Integration (MockMvc + real Spring context) | The full HTTP stack against a real, isolated in-memory database: the auth flow, all six task endpoints, validation failures, cross-user access denial, and every status code (200/201/204/400/401/404/409). Each test registers its own uniquely-named user and runs inside a rolled-back transaction, so tests never interfere with each other. |
| `TaskmanagerApplicationTests` | Smoke test | Confirms the full Spring application context wires up correctly — all beans resolve, no missing dependencies. |

Run with:

**macOS / Linux:**
```bash
./mvnw test
```

**Windows:**
```powershell
mvnw.cmd test
```

## References & Acknowledgments

- [Spring Boot Reference Documentation](https://docs.spring.io/spring-boot/documentation.html)
- [Spring Security Reference](https://docs.spring.io/spring-security/reference/)
- [jjwt (Java JWT) library](https://github.com/jwtk/jjwt)
- [Baeldung](https://www.baeldung.com/) — general Spring Boot/Security patterns
- Claude (Anthropic) was used as a development aid throughout — for scaffolding boilerplate (DTOs, test structure), debugging Spring Security/JWT configuration issues, and reviewing design tradeoffs. 
- All architectural decisions, debugging, and final implementation choices are my own.