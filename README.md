# Task Manager API

A RESTful task management API built with Java and Spring Boot — CRUD on tasks, mark-as-complete, JWT authentication, validation, and centralized error handling.

This guide walks through everything from cloning the repo to calling the API. For design decisions and the full endpoint reference, see [`DOCUMENTATION.md`](./DOCUMENTATION.md).

## Prerequisites

- Java 17+
- No need to install Maven — the project includes the Maven wrapper (`./mvnw`)

## Step 1 — Clone the repo

```bash
git clone https://github.com/Jaswanth-24/Task_Manager.git
cd Task_Manager
```

## Step 2 — Set environment variables

**macOS / Linux:**
```bash
export secret="a-long-random-string-at-least-32-characters-please"
export expiration=3600000
```

**Windows Command Prompt:**
```cmd
set secret=a-long-random-string-at-least-32-characters-please
set expiration=3600000
```

**Windows PowerShell:**
```powershell
$env:secret="a-long-random-string-at-least-32-characters-please"
$env:expiration="3600000"
```

**Running from IntelliJ instead of a terminal?** Exported shell variables won't reach the IDE. Set them under **Run → Edit Configurations → Environment variables** instead.

## Step 3 — Run the application

```bash
./mvnw spring-boot:run
```

Wait for this line in the console — it means the app is up:
```
Started TaskmanagerApplication in X.XXX seconds
```

The API is now running at `http://localhost:8080`.
## Step 4 — Testing the application

There are two ways to verify the app works: automated tests (fast, run by a script) and manual testing (calling the endpoints yourself to see the responses). Both are covered below.

### 4a. Automated tests

**macOS / Linux:**
```bash
./mvnw test
```

**Windows:**
```powershell
mvnw.cmd test
```

Expected output: `Tests run: 23, Failures: 0, Errors: 0`

### 4b. Manual testing (using Postman)

#### Register a user
- **Method:** `POST`
- **URL:** `http://localhost:8080/auth/register`
- **Headers:** `Content-Type: application/json`
- **Body (required fields: name, email, password):**
```json
{
  "name": "Alice",
  "email": "alice@example.com",
  "password": "password123"
}
```
- **Click Send.** Expect: `201 Created`
#### Log in and get a token
- **Method:** `POST`
- **URL:** `http://localhost:8080/auth/login`
- **Headers:** `Content-Type: application/json`
- **Body (required fields: email, password):**
```json
{
  "email": "alice@example.com",
  "password": "password123"
}
```
- **Click Send.** Response:
```json
{ "token": "eyJhbGciOi...", "email": "alice@example.com", "name": "Alice" }
```
**Copy the `token` value** from the response — you'll paste it into every request below. Wherever you see `<TOKEN>`, that's what goes there.

#### Create a task
- **Method:** `POST`
- **URL:** `http://localhost:8080/tasks`
- **Headers:**
    - `Content-Type: application/json`
    - `Authorization: Bearer <TOKEN>`
- **Body (required: title, dueDate — description and status are optional):**
```json
{
  "title": "Write report",
  "description": "Q3 summary for the team",
  "dueDate": "2026-08-01T17:00:00"
}
```
- **Click Send.** Response includes an `id` — **copy it**; wherever you see `<TASK_ID>` below, that's what goes there.
#### List all your tasks
- **Method:** `GET`
- **URL:** `http://localhost:8080/tasks`
- **Headers:** `Authorization: Bearer <TOKEN>`
- No body needed.
#### Get one task by id
- **Method:** `GET`
- **URL:** `http://localhost:8080/tasks/<TASK_ID>`
- **Headers:** `Authorization: Bearer <TOKEN>`
- No body needed.
#### Update a task
- **Method:** `PUT`
- **URL:** `http://localhost:8080/tasks/<TASK_ID>`
- **Headers:**
    - `Content-Type: application/json`
    - `Authorization: Bearer <TOKEN>`
- **Body (all four fields required — PUT replaces the whole task):**
```json
{
  "title": "Write report (revised)",
  "description": "Now includes regional breakdown",
  "dueDate": "2026-08-05T17:00:00",
  "status": "IN_PROGRESS"
}
```

#### Mark a task complete
- **Method:** `PATCH`
- **URL:** `http://localhost:8080/tasks/<TASK_ID>/complete`
- **Headers:** `Authorization: Bearer <TOKEN>`
- No body needed.
#### Delete a task
- **Method:** `DELETE`
- **URL:** `http://localhost:8080/tasks/<TASK_ID>`
- **Headers:** `Authorization: Bearer <TOKEN>`
- No body needed. Expect: `204 No Content`
  **Tip:** In Postman, headers go in the **Headers** tab of the request (not the Body tab) — click the tab, add a row, and type the key and value shown above.

That's the full flow. For every error case, every field's validation rules, and why things were built this way, see [`DOCUMENTATION.md`](./DOCUMENTATION.md).
## Tech Stack

| Category | Technology |
|---|---|
| Language | Java 21 |
| Framework | Spring Boot 3.5 |
| Web | Spring Web |
| Persistence | Spring Data JPA, H2 (file-based) |
| Security | Spring Security, JWT (jjwt) |
| Validation | Jakarta Bean Validation |
| Boilerplate | Lombok |
| Testing | JUnit 5, Mockito, MockMvc |
## Project Structure

```
src/main/java/com/project/taskmanager/
├── controller/    # REST endpoints
├── service/       # Business logic
├── repository/    # Spring Data JPA repositories
├── entity/        # JPA entities
├── dto/           # Request/response payloads
├── security/      # JWT filter, entry point, user details
├── exception/     # Custom exceptions + global handler
├── util/          # JWT utility
└── config/        # Security configuration
```

Data is stored in `./data/taskmanagerdb.mv.db` (H2 file mode) and persists between restarts. This file is git-ignored, so a fresh clone always starts empty.
