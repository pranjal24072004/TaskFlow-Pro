# Authentication and authorization

## Code map

| Component | Role |
|---|---|
| AuthController.java | Validates registration and login; normalizes email; calls password encoder and token service. |
| User.java / UserRepo.java | Stores user ID, normalized unique email, name, BCrypt password hash and role in MySQL. |
| JwtService.java | Signs a JWT containing the account email, issue time and 15-minute expiration; verifies the signature and parses the claims. |
| JwtFilter.java | Reads the Authorization header, verifies the token and loads the current account and role from the database. |
| SecurityConfig.java | Uses stateless Spring Security, BCrypt and origin-restricted CORS; protects API routes except signup/login. |
| CurrentUser.java | Resolves the authenticated account and checks administrator or leadership access. |
| TaskController.java / TaskRepo.java | Scope personal tasks by current account and absence of a project. |
| ProjectController.java | Enforces project membership, project ownership and task ownership/assignment rules. |
| AdminController.java / AdminBootstrap.java | Admin-only user directory and role changes; optional initial admin creation from private configuration. |
| UserView.java | Explicit public account data, omitting password hashes. |
| frontend/src/App.jsx | Stores the access token only in React memory; attaches it to API requests; clears it at sign-out or on a 401. |

## Request flow

```mermaid
sequenceDiagram
    actor U as User
    participant UI as React
    participant A as AuthController
    participant DB as MySQL
    participant J as JwtService
    participant F as JwtFilter
    participant P as Protected API
    U->>UI: Email and password
    UI->>A: POST /api/auth/login
    A->>DB: Find normalized email
    DB-->>A: User + BCrypt hash + role
    A->>A: Compare BCrypt hash
    A->>J: Create signed access token
    J-->>UI: Token through auth response
    UI->>F: GET /api/projects + Bearer token
    F->>J: Verify signature and expiration
    F->>DB: Load current account + role
    F->>P: Authenticated identity
    P->>P: Check role and resource permissions
    P->>DB: Authorized query
    P-->>UI: Only authorized data
```

Registration always creates an EMPLOYEE regardless of the client's submitted role. Plaintext passwords are used for registration/login and are not persisted. The API rejects passwords above BCrypt's 72-byte boundary; credentials and the signing secret must be kept out of logs, Git and frontend configuration. Use HTTPS for nonlocal environments.

The signed JWT is not an encrypted container: its claims are readable. It carries the email, not the password hash or privileges. Each API request reloads the account's current role. Do not rely on the role shown in React to enforce authorization.

## Authorization examples

- An employee cannot create a project or change roles.
- A manager can assign tasks only to accounts that are members of a project they own.
- An ordinary member can see their own project tasks and update status, but cannot reassign, delete or change another user's task.
- Personal task routes exclude project tasks even if a project task belongs to the current user.
- Nonmembers receive 404 rather than project details; authenticated users without management rights receive 403 for management operations.
- Invalid, expired or missing JWTs on protected endpoints receive 401.

## In-memory access token trade-off

An access token lasts 15 minutes. The browser keeps it in component state; refreshing the page clears the session. Sign-out discards the local token. The server does not yet maintain a refresh token, a revocation list, or a server-side session. A copied token remains usable until expiration unless the account is removed or signing key changes. Before production, add a carefully designed refresh/revocation flow, authentication abuse protections, audit logging, and HTTPS.
