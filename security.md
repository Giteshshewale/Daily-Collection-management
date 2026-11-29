# Daily Collection Application Security

This document explains the current security implementation for the React frontend and Spring Boot/MySQL backend. It describes what is protected today, how authentication and authorization work, and what still must be completed before production use.

> **Current status:** authentication is implemented, role-based authorization is partially implemented, and record/ownership-level authorization is not complete.

## 1. Security architecture

The application uses:

- React for the browser UI and client-side route guards.
- Spring Boot and Spring Security for backend authentication and authorization.
- MySQL `app_users` as the authoritative user store.
- BCrypt for password hashing.
- A signed JWT access token for API authentication.
- `ADMIN` and `COLLECTOR` roles.
- A MySQL token-revocation table for logout.

The backend is the security boundary. Hiding a button, menu, or route in React is not sufficient protection because a user can call an API directly.

## 2. Authentication workflow

### Login

1. React sends `POST /api/auth/login` with `usernameOrEmail` and `password`.
2. Spring Security loads the user from `app_users` by username or email.
3. BCrypt verifies the supplied password against `password_hash`.
4. Login fails if the credentials are wrong or the user status is not `ACTIVE`.
5. On success, Spring creates a signed JWT access token and records `LOGIN_SUCCESS` in the audit log.
6. React stores the access token and normalized user profile.
7. Every later API request sends `Authorization: Bearer <access-token>`.

Passwords are never returned to React and should never be logged or stored as plain text.

### JWT contents and validation

The access token contains:

- `iss`: configured issuer, currently `daily-collection` by default.
- `sub`: numeric `app_users.id`.
- `username`: authenticated username.
- `role`: `ADMIN` or `COLLECTOR`.
- `iat`: issue time.
- `exp`: expiration time.

The token is signed using the configured HMAC secret. For every bearer-token request, `JwtAuthenticationFilter`:

1. Extracts the bearer token.
2. Checks whether its SHA-256 hash is in `revoked_token`.
3. Verifies its signature, issuer, and expiration.
4. Reads the user ID from `sub`.
5. Reloads the current user from `app_users`.
6. Rejects authentication if the user no longer exists or is disabled.
7. Creates a Spring Security principal with `ROLE_ADMIN` or `ROLE_COLLECTOR`.

Reloading the user on every request means disabling an account invalidates its API access even before its JWT expires.

### Token type, storage, and expiration

- Only an **access token** is implemented.
- There is currently **no refresh token**.
- Default access-token lifetime: **60 minutes**.
- With Remember Me, React stores `auth_token` and `auth_user` in `localStorage`.
- Without Remember Me, they are stored in `sessionStorage`.
- Browser storage is readable by JavaScript. A successful XSS attack could steal the token, so preventing XSS is essential.

When the token expires, protected API calls return `401`. A complete frontend session-expiry handler that clears the session and redirects to login should be added.

### Logout

1. React calls `POST /api/auth/logout` with the current bearer token.
2. The backend stores a SHA-256 hash of the token and its expiration in `revoked_token`.
3. The backend records `LOGOUT_SUCCESS`.
4. React removes the token and user from both browser storage locations.
5. Reuse of that token is rejected even if it has not expired.

The raw token is not stored in the database. Expired revocation entries are cleaned when a later logout occurs; scheduled cleanup can be added.

## 3. User registration and passwords

- Registration endpoint: `POST /api/auth/register`.
- Required role: `ADMIN`.
- New users are stored in `app_users`.
- Usernames and email addresses must be unique according to application checks.
- New users default to `COLLECTOR` when no role is supplied.
- New users are created with status `ACTIVE`.
- Passwords use BCrypt strength 12.
- Forgot/reset password is intentionally not implemented.

The backend currently has bootstrap-admin support enabled by default. Default development credentials and JWT secrets in `application.properties` must not be used in production. Set strong values through environment variables and disable automatic bootstrap after provisioning an administrator.

## 4. Authentication versus authorization

**Authentication** answers: “Who is making this request?” JWT login and validation provide this.

**Role authorization** answers: “Is this user an admin or collector, and may that role perform this operation?” Spring `@PreAuthorize` provides this on selected endpoints.

**Ownership authorization** answers: “Does this collector own or have assignment to this specific customer/account/payment?” This is not yet consistently enforced by the backend.

Frontend filtering, such as showing a collector only customers whose `assignedCollectorId` matches their ID, is useful UI behavior but is not ownership security.

## 5. Backend public routes

These routes do not require a JWT:

| Method | Route | Purpose |
|---|---|---|
| POST | `/api/auth/login` | Authenticate and issue an access token |
| Any configured OpenAPI method | `/v3/api-docs/**` | OpenAPI specification |
| Any configured Swagger method | `/swagger-ui/**` | Swagger UI assets |
| Any configured Swagger method | `/swagger-ui.html` | Swagger UI entry |

Swagger/OpenAPI is publicly permitted by Spring Security even if its separate application feature setting is disabled. Production should disable it or restrict it to administrators/internal networks.

Every backend route not listed as public requires authentication because the security chain uses `anyRequest().authenticated()`.

## 6. Backend protected routes

### Admin-only routes

| Method | Route | Protection |
|---|---|---|
| POST | `/api/auth/register` | `ADMIN` |
| GET | `/api/users/collectors` | `ADMIN` |
| POST | `/api/customers` | `ADMIN` |
| PUT | `/api/customers/{customerId}` | `ADMIN` |
| DELETE | `/api/customers/{customerId}` | `ADMIN` |
| POST | `/api/bachat/accounts` | `ADMIN` |
| PUT | `/api/bachat/accounts/{id}` | `ADMIN` |
| PATCH | `/api/bachat/accounts/{id}/suspend` | `ADMIN` |
| PATCH | `/api/bachat/accounts/{id}/activate` | `ADMIN` |
| POST | `/api/bachat/closure/{accountId}` | `ADMIN` |

### Admin-or-collector routes

| Method | Route | Protection |
|---|---|---|
| GET | `/api/bachat/accounts` | `ADMIN` or `COLLECTOR` |
| GET | `/api/bachat/accounts/{id}` | `ADMIN` or `COLLECTOR` |
| GET | `/api/bachat/accounts/search` | `ADMIN` or `COLLECTOR` |
| POST | `/api/bachat/collections` | `ADMIN` or `COLLECTOR` |
| GET | `/api/bachat/collections` | `ADMIN` or `COLLECTOR` |
| GET | `/api/bachat/collections/{id}` | `ADMIN` or `COLLECTOR` |
| GET | `/api/bachat/accounts/{id}/collections` | `ADMIN` or `COLLECTOR` |
| GET | `/api/bachat/closure/{accountId}` | `ADMIN` or `COLLECTOR` |
| GET | `/api/bachat/dashboard` | `ADMIN` or `COLLECTOR` |
| GET | `/api/bachat/profile/{customerId}` | `ADMIN` or `COLLECTOR` |

The role check alone does not prove that a collector owns the requested Bachat account or customer. Service-level ownership checks must be verified and added wherever absent.

### Authenticated routes without explicit role rules

The following routes require a valid JWT but currently do not have a controller-level role restriction:

- `POST /api/auth/logout`
- `GET /api/customers`
- `GET /api/customers/search`
- `GET /api/customers/{customerId}`
- All `/api/data/**` routes described below.

Customer read endpoints must enforce assignment in the backend for collectors. They must not depend only on a collector ID supplied by the browser.

### Generic data routes: critical security gap

| Method | Route | Current protection |
|---|---|---|
| GET | `/api/data/{collectionName}` | Any authenticated user |
| GET | `/api/data/{collectionName}/{documentId}` | Any authenticated user |
| PUT | `/api/data/{collectionName}/{documentId}` | Any authenticated user |
| DELETE | `/api/data/{collectionName}/{documentId}` | Any authenticated user |
| POST | `/api/data/batch` | Any authenticated user |

These generic routes power multiple migrated frontend modules. Currently, an authenticated collector may be able to read, modify, or delete records outside their assignment by calling these APIs directly. React route guards and filters do not prevent this.

Before production, replace generic access with typed controllers/services or introduce a strict collection-operation policy that enforces:

- Allowed roles per collection and HTTP operation.
- The authenticated principal as the actor.
- Collector ownership/assignment for every record.
- Admin-only create, update, and delete where appropriate.
- Field allowlists to prevent privilege or finance-field manipulation.
- Audit logging for financial mutations.

## 7. Frontend routes

Frontend guards are navigation controls, not backend security.

### Public frontend route

| Route | Access |
|---|---|
| `/login` | Public; authenticated users are redirected to the dashboard |

### Routes available to any authenticated UI user

- `/dashboard`
- `/dashboard/:moduleId`
- `/customers`
- `/my-customers`
- `/customers/:customerId`
- `/bachat/dashboard`
- `/bachat/enroll`
- `/bachat/profile/:customerId`
- `/bachat/collections`
- `/bachat/collect`
- `/collections`
- `/collections/today`
- `/collection-history`
- `/pending-customers`
- `/emi-payments`
- `/emi-overdue`
- `/penalties`
- `/notifications`

Some pages hide actions based on role, but direct API authorization must still enforce the same rule.

### Admin-only frontend routes

- `/customers/add`
- `/customers/:customerId/edit`
- `/loans`
- `/loans/:loanId`
- `/reports`
- `/register`
- `/settings`

If a collector navigates to an admin-only React route, `ProtectedRoute` redirects them to `/collections`. An unauthenticated user is redirected to `/login`.

## 8. Role and ownership model

### ADMIN

Expected capabilities:

- Register and manage users.
- Create, edit, assign, and deactivate customers.
- View all customers and financial modules.
- Manage Bachat accounts and closures.
- Manage loans, reports, settings, and business-level actions.

### COLLECTOR

Expected capabilities:

- View only customers assigned to their own `app_users.id`.
- View only accounts, collections, loans, payments, and penalties belonging to assigned customers.
- Create collection/payment entries only for assigned customers.
- Never choose or submit a different collector identity as authority.
- Never create users, reassign customers, change system settings, or access global reports.

For collector operations, the backend must obtain the collector ID from the authenticated Spring principal/JWT subject. It must not trust `collectorId`, `assignedCollectorId`, role, totals, or ownership fields supplied by React.

## 9. HTTP security configuration

Current Spring Security configuration includes:

- Stateless sessions (`SessionCreationPolicy.STATELESS`).
- CSRF disabled.
- CORS allowlist from `app.cors.allowed-origins`.
- Allowed methods: GET, POST, PUT, PATCH, DELETE, OPTIONS.
- Allowed headers: Authorization, Content-Type, X-Request-ID.
- Frame embedding denied.
- Content-type sniffing protection.
- HSTS configured for HTTPS responses.
- JSON `401` response for missing/invalid authentication.
- JSON `403` response for insufficient authorization.

Disabling CSRF is reasonable for a stateless API that authenticates exclusively with an `Authorization` bearer header. Reassess CSRF protection if authentication moves into cookies.

## 10. Database security and sensitive data

- `app_users.password_hash` contains BCrypt hashes, not passwords.
- `revoked_token` contains token hashes, not raw tokens.
- `audit_log` records selected authentication/user actions.
- Customer identity, KYC, phone, address, and financial data are sensitive personal data.
- Cloudinary URLs are stored in MySQL; Cloudinary upload credentials and access policies must be protected separately.

Production requirements:

- Use a dedicated MySQL application account, not `root`.
- Grant only required permissions on the application database.
- Store database password, JWT secret, Cloudinary credentials, and bootstrap credentials in environment variables or a secret manager.
- Never commit production secrets.
- Use TLS for browser-to-backend, backend-to-MySQL, and Cloudinary traffic.
- Encrypt backups and restrict backup access.
- Define retention and deletion rules for customer/KYC data.

## 11. Audit logging

Currently recorded authentication-related events include successful login, failed login, logout, and user registration. Financial and administrative operations should also record:

- Actor user ID, username, and role.
- Action and affected entity ID.
- Timestamp and request ID.
- Previous and new values for sensitive changes, excluding passwords/tokens.
- Source IP and user agent where legally and operationally appropriate.
- Success or failure outcome.

Audit records should be append-only to normal application users and protected from collectors.

## 12. Current limitations and remaining work

Priority order:

1. **Secure or remove `/api/data/**`.** This is the largest current risk.
2. **Enforce collector ownership in backend services.** Apply it to customer reads and every related module.
3. **Add method authorization everywhere.** Explicitly document and enforce roles for every controller method.
4. **Add IDOR tests.** Prove collector A receives `403` or `404` for collector B's customer and records.
5. **Move secrets out of default configuration.** Replace development JWT/bootstrap/database defaults in production.
6. **Disable public Swagger in production.** Enable it only in controlled development environments.
7. **Handle token expiration globally in React.** Clear session and redirect to login on `401`.
8. **Strengthen browser token protection.** Maintain a strong Content Security Policy and prevent XSS; consider short-lived access tokens plus rotating HttpOnly refresh cookies if refresh sessions are introduced.
9. **Add login throttling.** Rate-limit repeated login failures and consider temporary account/IP backoff.
10. **Define password policy.** Minimum length, compromised-password checks, and administrative reset flow.
11. **Add user management.** Disable users, change roles safely, revoke all active sessions, and force password changes.
12. **Expand auditing and monitoring.** Alert on repeated login failures, forbidden access, privilege changes, and unusual financial actions.
13. **Add scheduled revocation cleanup.** Delete expired token hashes independently of logout traffic.
14. **Validate uploads.** Restrict file type, size, filenames, transformations, and Cloudinary delivery/access rules.
15. **Add security response headers at deployment.** Especially Content-Security-Policy, Referrer-Policy, and Permissions-Policy.
16. **Create backup and incident-response procedures.** Test restore operations and document secret/token rotation.

## 13. Required backend authorization pattern

Every business request should follow this sequence:

1. Validate the JWT and load the active user.
2. Check the required role with Spring Security.
3. Load the target record from MySQL.
4. If the user is a collector, compare the record's assigned collector ID with the authenticated principal ID.
5. Reject mismatches with `403 Forbidden` or use `404 Not Found` when hiding record existence is preferred.
6. Validate the requested state change and all monetary values on the backend.
7. Perform the transaction.
8. Write an audit event.
9. Return only fields the role is allowed to see.

Example policy logic:

```text
ADMIN     -> may access all records permitted for the operation
COLLECTOR -> may access only records assigned to principal.id
otherwise -> deny
```

## 14. Security test checklist

Tests should cover at least:

- Login with email and username.
- Wrong password and unknown user.
- Disabled user login and use of a previously issued token.
- Missing, malformed, expired, wrong-issuer, and wrong-signature JWTs.
- Logged-out/revoked token reuse.
- Collector calling every admin-only endpoint.
- Collector A reading, searching, updating, or deleting collector B's customer.
- Collector A accessing collector B's Bachat, collection, loan, EMI, penalty, FD, dashboard, or report data.
- Manipulated request bodies containing another collector ID.
- Generic data endpoint access for each role and collection.
- Duplicate email/username registration.
- CORS requests from allowed and disallowed origins.
- Upload type and size restrictions.
- SQL injection and malformed input handling.
- XSS payload storage and rendering.
- Concurrent financial updates and duplicate payment submission.

## 15. Production readiness statement

The application has a solid authentication foundation: BCrypt passwords, signed expiring JWT access tokens, active-user revalidation, logout revocation, stateless Spring Security, and initial role checks. It is **not yet production-secure** because generic data APIs and incomplete ownership enforcement can allow an authenticated user to exceed their intended access.

Production approval should require backend ownership controls, removal or strict authorization of generic data routes, security tests, externalized secrets, TLS, restricted database credentials, and operational monitoring.
