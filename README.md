# TaskFlow Pro

Manage private tasks and team projects in one React workspace. Managers assign work, employees update their own assignments, and each user can export a CSV of the tasks currently visible on their board.

**Java 17 · Spring Boot · Spring Security · Spring Data JPA · MySQL · React · Vite**

[Run locally](#run-locally) · [Try the demo workflow](#demo-workflow) · [API reference](#api-reference) · [Tests](#testing) · [Build history](https://github.com/pranjal24072004/TaskFlow-Pro/actions)

## How permissions work

What happens when a manager changes roles while still signed in? The API reads the current role for each request. The integration test keeps the original token, changes the manager to an employee and checks that deleting a team task now returns HTTP 403. An administrator can still complete the operation.

| Decision | Implementation | Evidence |
| --- | --- | --- |
| Use current account permissions | [JWT filter](backend/src/main/java/com/taskflow/JwtFilter.java) and [project checks](backend/src/main/java/com/taskflow/ProjectController.java) | [Role change with an existing token](backend/src/test/java/com/taskflow/TaskFlowIntegrationTest.java#L169-L178) |
| Isolate personal tasks from team work | [Personal task queries](backend/src/main/java/com/taskflow/TaskController.java) | [Ownership checks](backend/src/test/java/com/taskflow/TaskFlowIntegrationTest.java#L44-L84) |
| Keep the board, list and export consistent | [Shared filter and CSV formatter](frontend/src/taskReport.mjs) | [Report tests](frontend/test/taskReport.test.mjs) |

The backend exposes 18 HTTP operations across four controllers. The API reference groups operations that share a path.

## Features

- Personal workspace: create, edit, delete, and track private tasks.
- Team projects: managers or admins create projects, add registered members by email, and assign tasks.
- Employee workspace: view assigned tasks and update their status.
- Administrator dashboard: browse registered users and change employee/manager roles.
- Kanban and list views, task search, status/priority filters, deadlines, overdue indicators, and completion statistics.
- Export the currently filtered, authorized tasks to CSV.
- JWT authentication, password hashing, server-side permission checks, and integration tests.

## Run locally

Prerequisites: JDK 17+, Maven 3.9+, Node.js 20+, and MySQL 8 (or Docker Compose for the database).

### 1. Start the database

Option A — Docker: from the repository root, set a database password in your shell and run:

```bash
export DB_PASSWORD='choose-a-strong-local-password'
docker compose up -d db
```

Option B — use an existing local MySQL instance:

```sql
CREATE DATABASE taskflow;
CREATE USER 'taskflow'@'localhost' IDENTIFIED BY 'choose-a-strong-local-password';
GRANT ALL PRIVILEGES ON taskflow.* TO 'taskflow'@'localhost';
```

### 2. Start the API

The application reads configuration from environment variables, not the .env file itself. See .env.example.

```bash
export DB_URL='jdbc:mysql://localhost:3306/taskflow'
export DB_USER=taskflow
export DB_PASSWORD='choose-a-strong-local-password'
export JWT_SECRET="$(openssl rand -base64 48)"
# Optional: create an initial admin using a brand-new email.
export ADMIN_EMAIL='admin@example.test'
export ADMIN_PASSWORD='choose-a-unique-admin-password'
cd backend
mvn spring-boot:run
```

Windows PowerShell: use `$env:DB_USER='taskflow'` (and the same syntax for the other variables). Generate and set a private random JWT_SECRET of at least 32 UTF-8 bytes. The API listens on port 8080 by default.

### 3. Start the UI

Open a separate terminal, from the repository root:

```bash
cd frontend
npm install
npm run dev
```

Visit http://localhost:5173. VITE_API_URL defaults to http://localhost:8080. Keep FRONTEND_ORIGIN equal to the browser's exact origin if using a different port.

## Demo workflow

1. Register a manager-to-be and an employee using two separate emails.
2. Sign in with the optional administrator configured above. Open **User management**, and promote the first account to Manager.
3. Sign out and sign in as the manager. Create a project, then add the employee by email under Members.
4. Create a task with a priority and due date, and assign it to that employee.
5. Sign in as the employee. Open the project to see only their assignments and move a task to In progress or Done.
6. Sign in as the manager again to view team-wide progress and export a filtered CSV.

An administrator is created only if the configured email is unused. The startup process never elevates an existing employee or resets an existing administrator's password. Remove the bootstrap credentials from the environment after the initial admin is created. Do not commit real credentials.

## Architecture

```mermaid
flowchart TD
    UI[React workspace] -->|REST + Bearer JWT| FILTER[Spring Security + JWT filter]
    UI -->|Sign in / register| AUTH[Auth controller]
    AUTH --> HASH[BCrypt + JWT service]
    HASH --> USERS[(Users)]
    FILTER --> AUTHZ[Current user + role and resource checks]
    AUTHZ --> PERSONAL[Personal task API]
    AUTHZ --> PROJECT[Project API]
    AUTHZ --> ADMIN[Admin API]
    PERSONAL --> JPA[Spring Data JPA]
    PROJECT --> JPA
    ADMIN --> JPA
    JPA --> DB[(MySQL)]
```

| Capability | Employee | Manager | Admin |
|---|---|---|---|
| Own private tasks | CRUD | CRUD | CRUD |
| Join projects | Added by manager/admin | Added by manager/admin | All projects |
| Create projects | No | Yes | Yes |
| Manage members, assign/edit/delete tasks | No | Own projects only | All projects |
| View team tasks | Own assignments | All in own projects; own assignments elsewhere | All project tasks |
| Change assigned task status | Yes | Yes | Yes |
| Change user roles | No | No | Employee/manager only |

Personal tasks remain inaccessible to other users, including administrators. Managers can manage only projects they own, not projects they merely join. A demoted manager loses management privileges on subsequent API requests.

## API reference

Every endpoint except register and login requires `Authorization: Bearer <accessToken>`.

| Method | Endpoint | Purpose |
|---|---|---|
| POST | /api/auth/register | Create employee account |
| POST | /api/auth/login | Sign in, receive access token |
| GET | /api/auth/me | Current account profile |
| GET / POST | /api/tasks | List/create private tasks |
| PUT / DELETE | /api/tasks/{id} | Update/delete own private task |
| GET / POST | /api/projects | List accessible/create project |
| GET | /api/projects/{id} | Authorized project details |
| POST | /api/projects/{id}/members | Add account by email |
| DELETE | /api/projects/{id}/members/{userId} | Remove member with no assigned tasks |
| POST | /api/projects/{id}/tasks | Assign a new project task |
| PUT / DELETE | /api/projects/{id}/tasks/{taskId} | Edit/delete project task |
| PUT | /api/projects/{id}/tasks/{taskId}/status | Update assigned task status |
| GET | /api/admin/users | Administrator user directory |
| PUT | /api/admin/users/{id}/role | Promote/demote employee/manager |

Example register request:

```bash
curl -X POST http://localhost:8080/api/auth/register \
  -H 'Content-Type: application/json' \
  -d '{"fullName":"Alex","email":"alex@example.test","password":"ExamplePassword123!"}'
```

See [authentication and authorization guide](docs/AUTHENTICATION.md) for request flow, credentials, tokens, and permission checks.

## Testing

From the repository root, run the report tests with Node.js 20+ without installing packages.

```bash
node --test frontend/test/taskReport.test.mjs
```

The tests cover combined filters, export scope, quoting, missing priorities and spreadsheet input. Run the Spring Boot integration suite separately.

```bash
cd backend
mvn test
```

The H2-backed MockMvc integration tests cover registration, login, password hashes, invalid/missing JWTs, personal task isolation, admin-only roles, manager access, project membership, assignment, status changes, and role revocation.

```bash
cd frontend
npm install
npm run build
```

The MySQL-backed demo flow above is also recommended for end-to-end verification. H2 tests do not replace MySQL integration testing.

## Security and scope

This is a portfolio MVP, not a production-hardened service. Access tokens are signed and expire in 15 minutes. The React app holds them in memory, not localStorage; reloading requires a fresh login. There is no refresh-token or revocation service yet. Logout clears the browser's token, not a stolen copy of it. Configure a strong private JWT secret, HTTPS and managed secrets before exposing the API publicly. Additional production work includes login rate limiting, email verification, password recovery, audit logs, pagination, concurrency handling, database migrations, and deployment monitoring.

For an existing local v1 database, back it up before starting v2. Hibernate's development schema update adds project and priority fields; pre-existing tasks remain personal and default to medium priority when priority is unset. This compatibility path is not a substitute for a tested migration.
