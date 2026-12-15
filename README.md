# Task Tracker — Java Backend

A REST API for personal and team-based task management. Users can register, sign in, manage their profile, create tasks, invite teammates, assign work, track status, search and filter tasks, and collaborate through comments and downloadable files.

## Technology stack

- Java 21, Spring Boot 3.5.8, Maven
- Spring MVC, Spring Security, Bean Validation, Spring Data JPA / Hibernate
- PostgreSQL 16 (persistent database); H2 (local development and integration tests)
- Flyway migrations, BCrypt password hashing, revocable bearer tokens
- JUnit 5, MockMvc, GitHub Actions

## Getting started

Prerequisites: JDK 21 and Maven 3.9+ (Docker optional). No API keys are required.

```bash
mvn clean verify
mvn spring-boot:run
```

The API runs at `http://localhost:8080/api`. By default, it uses a persistent H2 database under `data/`, which is excluded from Git. Flyway automatically creates the schema. Do not expose this development configuration to the internet.

### PostgreSQL (recommended database)

Copy `.env.example` to `.env` and choose a strong local database password. Start PostgreSQL:

```bash
cp .env.example .env
# Edit .env to set a password before continuing.
docker compose up -d --wait
export DB_URL=jdbc:postgresql://localhost:5432/tasktracker
export DB_USER=tasktracker
# Set DB_PASSWORD to the same value used in .env, without committing it.
read -rs DB_PASSWORD; export DB_PASSWORD; echo
mvn spring-boot:run
```

PowerShell users can set the equivalent `$env:DB_URL`, `$env:DB_USER` and `$env:DB_PASSWORD` environment variables. The application also supports an external PostgreSQL database through these variables. Run `docker compose down` to stop the local database; `docker compose down -v` also destroys its data.

## Architecture

```text
HTTP request -> Spring Security -> REST Controller -> Service -> Repository -> Database
                    |                  |                |
             bearer token check   DTO validation   authorization + transactions
```

The Java package `com.example.tasktracker` contains separate controller, service, repository, entity and DTO classes. Controllers handle HTTP and input validation; services implement business logic and access control; repositories encapsulate database access. DTOs prevent exposing credentials and attachment contents. Flyway owns the database schema; Hibernate validates it on startup. Task updates use optimistic locking.

```mermaid
erDiagram
    APP_USERS ||--o{ AUTH_SESSIONS : authenticates
    APP_USERS ||--o{ TEAMS : owns
    APP_USERS ||--o{ TEAM_MEMBERS : joins
    TEAMS ||--o{ TEAM_MEMBERS : contains
    TEAMS ||--o{ INVITATIONS : invites
    TEAMS o|--o{ TASKS : contains
    APP_USERS ||--o{ TASKS : creates
    APP_USERS ||--o{ TASKS : assigned_to
    TASKS ||--o{ TASK_COMMENTS : has
    TASKS ||--o{ TASK_ATTACHMENTS : has
    APP_USERS ||--o{ TASK_COMMENTS : writes
    APP_USERS ||--o{ TASK_ATTACHMENTS : uploads
```

## Authentication and access control

Register and log in, then send `Authorization: Bearer <accessToken>` on every protected request. Passwords are hashed with BCrypt (cost 12), never returned in API responses. Tokens are cryptographically random 256-bit opaque values; only their SHA-256 hashes are stored in the database. Sessions expire after 24 hours, and logout deletes the current session immediately. Expired sessions are cleaned up hourly. This intentionally uses opaque bearer tokens rather than JWTs, making revocation straightforward without a JWT denylist. Use HTTPS outside local development.

| Action | Permission |
|---|---|
| Create personal task | Any authenticated user; visible only to its creator |
| Create team task | Team members; assignee must also be a member |
| View team tasks, comment, upload/download | Team members only |
| Update details, reassign or delete a task | Task creator or team owner |
| Change status | Assignee, task creator or team owner |
| Delete attachment | Uploader, task creator or team owner |
| Invite a member | Team owner only |
| Accept invitation | Signed-in account matching invitation email |

## REST endpoints

All paths below start with `/api`. Except registration and login, a bearer token is required.

| Method | Endpoint | Description | Success |
|---|---|---|---|
| POST | `/auth/register` | Register | 201 |
| POST | `/auth/login` | Obtain bearer token | 200 |
| POST | `/auth/logout` | Revoke current token | 204 |
| GET | `/users/me` | View profile | 200 |
| PUT | `/users/me` | Update display name | 200 |
| POST | `/teams` | Create a team | 201 |
| GET | `/teams` | List my teams | 200 |
| GET | `/teams/{id}` | Team details | 200 |
| GET | `/teams/{id}/members` | Team member list | 200 |
| POST | `/teams/{id}/invitations` | Invite by email | 200 |
| GET | `/invitations/me` | My pending invitations | 200 |
| POST | `/invitations/{id}/accept` | Join invited team | 200 |
| POST | `/tasks` | Create personal or team task | 201 |
| GET | `/tasks` | List, filter, search and sort visible tasks | 200 |
| GET | `/tasks/{id}` | Task details | 200 |
| PUT | `/tasks/{id}` | Replace editable details | 200 |
| PATCH | `/tasks/{id}/status` | Change task status | 200 |
| PATCH | `/tasks/{id}/assignee` | Assign to a teammate | 200 |
| DELETE | `/tasks/{id}` | Delete task and related content | 204 |
| POST | `/tasks/{id}/comments` | Add comment | 201 |
| GET | `/tasks/{id}/comments` | List comments | 200 |
| POST | `/tasks/{id}/attachments` | Multipart upload (`file`) | 201 |
| GET | `/tasks/{id}/attachments` | List metadata | 200 |
| GET | `/tasks/{id}/attachments/{attachmentId}/download` | Download file | 200 |
| DELETE | `/tasks/{id}/attachments/{attachmentId}` | Delete attachment | 204 |

Task status values: `OPEN`, `IN_PROGRESS`, `COMPLETED`. Due dates are ISO dates (`YYYY-MM-DD`). Task list query parameters can be combined:

| Parameter | Meaning |
|---|---|
| `assignedToMe=true` | Only tasks assigned to the caller |
| `teamId=1` | Filter to a particular team |
| `status=OPEN` | Filter by status |
| `search=login` | Case-insensitive literal title/description search |
| `page=0&size=20` | Zero-based pagination; maximum size 100 |
| `sortBy=dueDate&direction=asc` | Sort by `id`, `title`, `dueDate`, `createdAt`, `updatedAt` or `status` |

Comments and attachment lists also accept `page` and `size`. Paginated responses contain `content`, `page`, `size`, `totalElements`, `totalPages`.

## Demo workflow

The following examples use cURL and `jq`. Register unique email addresses when repeating the demo, or use the existing account login.

```bash
BASE=http://localhost:8080/api
curl -sS -X POST "$BASE/auth/register" -H 'Content-Type: application/json' \
  -d '{"email":"owner@example.com","displayName":"Owner","password":"DemoPassword123!"}'
curl -sS -X POST "$BASE/auth/register" -H 'Content-Type: application/json' \
  -d '{"email":"member@example.com","displayName":"Member","password":"DemoPassword123!"}'
OWNER=$(curl -fsS -X POST "$BASE/auth/login" -H 'Content-Type: application/json' \
  -d '{"email":"owner@example.com","password":"DemoPassword123!"}' | jq -r .accessToken)
MEMBER_LOGIN=$(curl -fsS -X POST "$BASE/auth/login" -H 'Content-Type: application/json' \
  -d '{"email":"member@example.com","password":"DemoPassword123!"}')
MEMBER=$(echo "$MEMBER_LOGIN" | jq -r .accessToken)
MEMBER_ID=$(echo "$MEMBER_LOGIN" | jq -r .user.id)
TEAM=$(curl -fsS -X POST "$BASE/teams" -H "Authorization: Bearer $OWNER" -H 'Content-Type: application/json' \
  -d '{"name":"Backend Team","description":"Task tracker demo"}' | jq -r .id)
INVITE=$(curl -fsS -X POST "$BASE/teams/$TEAM/invitations" -H "Authorization: Bearer $OWNER" -H 'Content-Type: application/json' \
  -d '{"email":"member@example.com"}' | jq -r .id)
curl -fsS -X POST "$BASE/invitations/$INVITE/accept" -H "Authorization: Bearer $MEMBER"
TASK=$(curl -fsS -X POST "$BASE/tasks" -H "Authorization: Bearer $OWNER" -H 'Content-Type: application/json' \
  -d "{\"title\":\"Implement login\",\"description\":\"Secure authentication\",\"dueDate\":\"2030-01-01\",\"teamId\":$TEAM}" | jq -r .id)
curl -fsS -X PATCH "$BASE/tasks/$TASK/assignee" -H "Authorization: Bearer $OWNER" -H 'Content-Type: application/json' \
  -d "{\"assigneeId\":$MEMBER_ID}"
curl -fsS "$BASE/tasks?assignedToMe=true&status=OPEN&search=login&sortBy=dueDate&direction=asc" -H "Authorization: Bearer $MEMBER"
curl -fsS -X POST "$BASE/tasks/$TASK/comments" -H "Authorization: Bearer $MEMBER" -H 'Content-Type: application/json' \
  -d '{"body":"Implementation ready for review."}'
printf 'Demo attachment\n' > /tmp/tasktracker-demo.txt
ATTACHMENT=$(curl -fsS -X POST "$BASE/tasks/$TASK/attachments" -H "Authorization: Bearer $MEMBER" \
  -F 'file=@/tmp/tasktracker-demo.txt' | jq -r .id)
curl -fsS "$BASE/tasks/$TASK/attachments/$ATTACHMENT/download" -H "Authorization: Bearer $OWNER" -o /tmp/tasktracker-download.txt
curl -fsS -X PATCH "$BASE/tasks/$TASK/status" -H "Authorization: Bearer $MEMBER" -H 'Content-Type: application/json' \
  -d '{"status":"COMPLETED"}'
curl -fsS -X PUT "$BASE/users/me" -H "Authorization: Bearer $MEMBER" -H 'Content-Type: application/json' \
  -d '{"displayName":"Updated Member"}'
curl -fsS -X POST "$BASE/auth/logout" -H "Authorization: Bearer $MEMBER"
# Expected: HTTP 401 after logout.
curl -i "$BASE/users/me" -H "Authorization: Bearer $MEMBER"
```

For a personal task, omit `teamId` and `assigneeId` when creating it. For full task updates, send `title`, `description`, `dueDate` and `status` to the PUT endpoint. Attachments are capped at 5 MB, stored in the database with generated IDs, and served as downloads rather than executable inline content.

## Errors and tests

Validation failures return HTTP 400 with field-level errors. Other expected responses include 401 (unauthenticated or invalid credentials), 403 (permission denied), 404 (missing resource), 409 (conflict), and 413 (upload too large). Error responses use Spring's Problem Details format; internal stack traces are not exposed.

```bash
mvn clean verify
```

`TaskTrackerIntegrationTest` exercises registration, duplicate/invalid input, authentication, profile updates, logout, expiry, team creation, invitation acceptance, task assignment, search, filtering, task CRUD, comments, attachment upload/download, and unauthorized access. GitHub Actions runs Maven verification against both H2 and PostgreSQL on pushes and pull requests.

## Scope and future improvements

All mandatory user-story flows are implemented. Invitations are in-app and use email identity, not actual email delivery; a production deployment should add verified-email enrollment and expiring invitation secrets. The profile currently supports display-name updates. Real-time notifications and AI description generation are optional extensions and are not implemented. Additional production improvements include login rate limiting, password reset, email verification, file malware scanning, object storage, audit logs, metrics and deployment security. The integration suite defaults to H2 locally; CI is configured to repeat it against PostgreSQL. Verify both builds before deployment.
