# TaskFlow Pro — Full-Stack Fresher Project

A functioning **starter MVP** with React, Spring Boot, JWT access-token authentication, MySQL, and per-user task CRUD. The UI includes a dashboard, status changes, due dates, and login/signup.

## Requirements
- JDK 17+
- Maven 3.9+
- Node.js 18+
- MySQL 8+

## 1. Database
Create a local database and user (or adapt your own database settings):
```sql
CREATE DATABASE taskflow;
CREATE USER 'taskflow'@'localhost' IDENTIFIED BY 'choose-a-strong-password';
GRANT ALL PRIVILEGES ON taskflow.* TO 'taskflow'@'localhost';
```

## 2. Run backend
The Spring Boot app reads DB_URL, DB_USER, DB_PASSWORD, JWT_SECRET, and FRONTEND_ORIGIN from your environment (see `.env.example`). **Java does not automatically read a `.env` file**.

Example, macOS/Linux:
```bash
export DB_URL='jdbc:mysql://localhost:3306/taskflow'
export DB_USER='taskflow'
export DB_PASSWORD='choose-a-strong-password'
export JWT_SECRET="$(openssl rand -base64 48)"
cd backend
mvn spring-boot:run
```

For Windows PowerShell, set `$env:DB_USER='taskflow'`, `$env:DB_PASSWORD='...'`, and `$env:JWT_SECRET='...'` before running Maven.

## 3. Run frontend
```bash
cd frontend
npm install
npm run dev
```
Open http://localhost:5173, register, and create your first task. Frontend uses `VITE_API_URL` (defaults to `http://localhost:8080`).

## API
| Method | Endpoint | Access | Purpose |
|---|---|---|---|
| POST | /api/auth/register | Public | Creates EMPLOYEE account with BCrypt-hashed password |
| POST | /api/auth/login | Public | Returns 15-minute JWT access token |
| GET | /api/tasks | JWT | Get own tasks only |
| POST | /api/tasks | JWT | Create own task |
| PUT | /api/tasks/{id} | JWT | Update own task |
| DELETE | /api/tasks/{id} | JWT | Delete own task |

Use `Authorization: Bearer <accessToken>` in protected requests. Example:
```bash
curl -X POST http://localhost:8080/api/auth/register -H 'Content-Type: application/json' -d '{"fullName":"Alex","email":"alex@example.com","password":"ExamplePassword123!"}'
```

## Security choices and limitations
- Passwords are hashed with BCrypt; only hashes are persisted.
- JWTs are signed on the server with environment secret, expire in 15 minutes, and are verified for every protected request.
- Browser holds access token **in React memory only** (never localStorage); **refresh tokens are not implemented**. Reloading requires signing in again; logout clears in-memory access token but does not revoke a previously issued JWT. Add server-side refresh-token rotation/revocation before production.
- A user can access/change/delete only their own tasks. Registration always assigns EMPLOYEE, preventing privilege escalation via client-submitted roles.
- Role data is included in Spring Security principal but MANAGER/ADMIN role workflows are **not** implemented yet.
- The README and project structure are a learner-friendly starter, **not production hardened**. Before deployment: implement rate-limited login, email verification, audit logging, secure refresh cookie with CSRF defenses, production-grade schema migrations, tests, secret management, HTTPS, monitoring, and pagination. Do not keep real secrets in source control.

## Resume talking points
Designed a React + Spring Boot + MySQL task management MVP with JWT-based protected REST endpoints, BCrypt password hashing, per-user data isolation, and task lifecycle controls. Explain the 15-minute JWT and known production-hardening steps honestly.

## Next phases
1. Manager/Admin controls, task assignments, team permissions.
2. Pagination, search/filtering, task history, file attachments.
3. Refresh token rotation, revoke/logout, email verification, reset password.
4. JUnit integration tests, Docker Compose, CI/CD and cloud deployment.

## Architecture and authentication
```mermaid
flowchart TD
    A[React login form] --> B[AuthController]
    B --> C[UserRepo + BCrypt]
    C --> D[(MySQL users)]
    B --> E[JwtService signs a 15-minute JWT]
    E --> A
    F[React task request + Bearer token] --> G[JwtFilter]
    G --> H[Spring Security context]
    H --> I[TaskController]
    I --> J[TaskRepo: owner-scoped query]
    J --> K[(MySQL tasks)]
```

| File | Responsibility |
|---|---|
| `AuthController.java` | Validates signup/login, hashes passwords, and issues tokens |
| `JwtService.java` | Signs and validates tokens with the server-side secret |
| `JwtFilter.java` | Loads the current user's identity and role after signature validation |
| `SecurityConfig.java` | Protects API routes and configures CORS for the React origin |
| `TaskController.java` / `TaskRepo.java` | Reads and modifies tasks only for the authenticated owner |
| `frontend/src/App.jsx` | Holds the access token in memory and sends the Authorization header |

Invalid or missing access tokens return HTTP 401. Another user's task ID is deliberately treated as not found (404).

## Automated integration test
Run `mvn test` in `backend`. The included integration test uses H2 rather than your local MySQL and covers signup, password hashing, login, malformed/missing tokens, task creation/update/deletion, and cross-account access prevention. H2 is a test dependency only.

For the frontend, run `npm install` followed by `npm run build`. Local dependencies must be available. End-to-end verification against MySQL remains a required step before using the app with real data.

### Optional Docker database
Instead of installing MySQL directly, install Docker with Compose, set a strong local DB_PASSWORD, and run `docker compose up -d db` at the project root. The container stores data in a named volume and exposes port 3306 on localhost. Set DB_USER to taskflow in the backend shell and use the same DB_PASSWORD. Do not commit the local `.env` file.
