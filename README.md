# SAIBACHATGAT Finance — Daily Collection System

SAIBACHATGAT Finance is a role-based finance and collection application built with a React frontend and a Spring Boot/MySQL backend. It manages customers, Bachat savings, daily collections, loans, EMI payments, penalties, fixed deposits, dashboards, reports, users, notifications, and settings.

This README documents the project as it exists in the repository today: architecture, workflows, request/response flow, controllers, models, tables, frontend files, module tabs, user permissions, and known migration gaps.

For the detailed security audit and remaining authorization work, also read [security.md](security.md).

## 1. Technology stack

### Frontend

- React 19
- React Router 7
- Vite 8
- Tailwind CSS 3
- React Hot Toast
- React Icons
- Cloudinary for customer image uploads

### Backend

- Java 21
- Spring Boot 3.5
- Spring Web MVC
- Spring Security
- Spring Data JPA/Hibernate
- Bean Validation
- MySQL Connector/J
- JJWT
- Springdoc OpenAPI/Swagger
- Maven

### Data and authentication

- MySQL database: `daily_collection`
- Users: `app_users`
- Passwords: BCrypt strength 12
- Authentication: JWT bearer access token
- Roles: `ADMIN`, `COLLECTOR`
- Token lifetime: 60 minutes by default
- Logout: token hash stored in `revoked_token`
- Real-time updates: intentionally not used; pages reload data through HTTP

## 2. Repository structure

```text
daily-collection/
├── frontend/                 React/Vite application
│   └── src/
│       ├── components/       Reusable forms, tables, cards and layout pieces
│       ├── context/          Authentication and dashboard state
│       ├── hooks/            Shared React hooks
│       ├── layouts/          Authenticated dashboard shell
│       ├── pages/            Route-level module screens
│       ├── routes/           Route definitions, guards and lazy loading
│       ├── services/         Backend, data, finance and Cloudinary operations
│       └── utils/            Dates, money, formatting and constants
├── backend/                  Spring Boot application
│   └── src/main/
│       ├── java/com/dailycollection/
│       │   ├── auth/         Login, registration and users
│       │   ├── bachat/       Typed Bachat API
│       │   ├── common/       API wrappers, pagination and audit
│       │   ├── config/       Bootstrap, OpenAPI and request filters
│       │   ├── customer/     Typed customer API
│       │   ├── data/         Generic MySQL JSON-document API
│       │   ├── exception/    Central error handling
│       │   ├── security/     JWT and Spring Security
│       │   └── util/         Request context
│       └── resources/application.properties
├── README.md                 Main project and workflow documentation
└── security.md               Detailed security documentation and gap analysis
```

## 3. Current architecture: two backend data paths

The project currently has two persistence paths because the Firebase-style frontend was migrated incrementally.

### Path A: generic document compatibility API

Most frontend modules use `frontend/src/services/dataClient.js`. It provides Firebase-like functions (`collection`, `doc`, `getDoc`, `getDocs`, `setDoc`, `updateDoc`, queries and batches), but sends HTTP requests to Spring Boot instead of Firebase.

```text
React page
  -> module service
  -> dataClient.js
  -> /api/data/{collection}/{document}
  -> DataDocumentController
  -> DataDocumentService
  -> data_document.payload JSON in MySQL
```

This path currently supports Customers in the active React UI, Daily Collections, Bachat UI data, Loans, EMI, Penalties, FD, Dashboard, Reports, Notifications and Settings.

### Path B: typed Spring/JPA APIs

Authentication and collector lookup use typed APIs. Dedicated typed Customer and Bachat controllers also exist:

```text
HTTP request
  -> typed controller and DTO validation
  -> service business rules
  -> JPA repository
  -> relational table
```

Typed paths include:

- `/api/auth/**` -> `app_users`, `audit_log`, `revoked_token`
- `/api/users/collectors` -> `app_users`
- `/api/customers/**` -> singular JPA table `customer`
- `/api/bachat/**` typed controllers -> singular JPA tables `bachat_account`, `bachat_collection`, `bachat_closure`

The active React customer and much of the Bachat UI still primarily use Path A. Therefore, similarly named singular, plural, and JSON-document records can coexist. This is a migration state, not the final desired architecture.

## 4. End-to-end request and response workflow

### Normal authenticated request

1. A page calls a function in `frontend/src/services`.
2. `apiClient.js` reads `auth_token` from `localStorage` or `sessionStorage`.
3. It sends the request to `VITE_API_BASE_URL` (default `http://localhost:9090/api`).
4. It adds `Authorization: Bearer <JWT>`.
5. `RequestIdFilter` creates or propagates `X-Request-ID`.
6. `JwtAuthenticationFilter` validates the token, checks revocation, reloads the active user and sets the Spring principal.
7. Spring Security verifies route and `@PreAuthorize` rules.
8. The controller validates and delegates to a service.
9. The service applies business rules and uses a repository.
10. The backend returns JSON.
11. `apiClient.js` unwraps `body.data` for standard `ApiResponse` responses.
12. React updates component state and renders the result.

### Standard success response

Typed auth/customer and generic data endpoints generally use:

```json
{
  "success": true,
  "requestId": "request-uuid",
  "timestamp": "2026-07-19T00:00:00Z",
  "message": "Operation completed.",
  "data": {}
}
```

Some typed Bachat controllers currently return DTOs or Spring `Page` directly rather than wrapping them in `ApiResponse`.

### Standard error response

`GlobalExceptionHandler` and Spring Security return structured errors similar to:

```json
{
  "success": false,
  "requestId": "request-uuid",
  "timestamp": "2026-07-19T00:00:00Z",
  "status": 400,
  "code": "VALIDATION_FAILED",
  "message": "Request validation failed.",
  "path": "/api/example",
  "validationErrors": [
    { "field": "mobile", "message": "must not be blank" }
  ]
}
```

Expected HTTP meanings:

- `400`: malformed or validation failure
- `401`: missing, expired, revoked or invalid authentication
- `403`: authenticated but insufficient permission
- `404`: resource not found
- `409`: duplicate/conflicting state
- `500`: unexpected backend/database failure

## 5. Authentication workflow

### Login

Frontend files:

- `pages/LoginPage.jsx`: login page and redirect.
- `components/LoginForm.jsx`: email/password form.
- `services/authService.js`: calls `/auth/login` and normalizes the user.
- `services/apiClient.js`: stores token and user.
- `context/AuthContext.jsx`: exposes `user`, `login`, `logout`, and loading state.

Backend files:

- `AuthController.login`: receives the request.
- `LoginRequest`: `usernameOrEmail`, `password`.
- `AuthService.login`: authenticates and audits the attempt.
- `CurrentUserDetailsService`: loads `app_users`.
- `PasswordConfig`: BCrypt verification.
- `JwtService`: generates the signed token.
- `AuthResponse`: token, token type, expiry seconds, user.

Example request:

```http
POST /api/auth/login
Content-Type: application/json

{
  "usernameOrEmail": "admin@gmail.com",
  "password": "your-password"
}
```

Example data payload:

```json
{
  "accessToken": "eyJ...",
  "tokenType": "Bearer",
  "expiresInSeconds": 3600,
  "user": {
    "id": 1,
    "username": "admin",
    "email": "admin@gmail.com",
    "fullName": "System Admin",
    "role": "ADMIN",
    "status": "ACTIVE"
  }
}
```

### Registration

- UI route: `/register`, admin only.
- Frontend: `RegisterPage.jsx`, `RegisterForm.jsx`, `authService.registerUser`.
- Backend: `AuthController.register`, `RegisterRequest`, `AuthService.register`.
- MySQL: new row in `app_users`; audit row in `audit_log`.
- Password is BCrypt-hashed before saving.
- The created user is currently active immediately.

### Collector dropdown

- `customerService.getMeta()` calls `GET /api/users/collectors`.
- `UserController.listActiveCollectors()` reads active `COLLECTOR` records from `app_users`.
- `CustomerForm.jsx` displays `fullName` as the collector option.
- Assigned IDs are normalized to text in the document-style customer record.

### Logout

- `authService.logoutUser()` calls `POST /api/auth/logout`.
- `AuthController.logout()` hashes and revokes the token.
- `AuthService.recordLogout()` writes audit history.
- React clears `auth_token` and `auth_user` from both browser storage types.

## 6. Frontend routing and role access

`routes/AppRouter.jsx` defines routes. `routes/ProtectedRoute.jsx` redirects unauthenticated users to `/login` and redirects collectors away from admin-only pages. These are UI controls; the backend must enforce actual security.

### Public route

| Route | Page | Purpose |
|---|---|---|
| `/login` | `LoginPage.jsx` | Sign in with email/username and password |

### Shared authenticated tabs

| Tab/route | Main page | Admin | Collector | Main responsibility |
|---|---|---:|---:|---|
| Dashboard `/dashboard` | `DashboardPage.jsx` | Yes, global | Yes, scoped | Finance summaries, available balance, module totals and activity |
| Module Dashboard `/dashboard/:moduleId` | `ModuleDashboardPage.jsx` | Yes | Yes where shown | Module-specific metrics, lists and actions |
| Customers `/customers` | `CustomersPage.jsx` | All customers | Technically route-accessible | Search/list customer profiles |
| My Customers `/my-customers` | `CustomersPage.jsx` | Route-accessible | Assigned only in UI | Collector’s assigned customers |
| Customer Profile `/customers/:customerId` | `CustomerDetailsPage.jsx` | Yes | Assigned-only behavior expected | Identity and module information |
| Bachat Dashboard `/bachat/dashboard` | `ModuleDashboardPage.jsx` | Global | Accessible | Bachat totals and accounts |
| Bachat Enroll `/bachat/enroll` | `ModuleDashboardPage.jsx` | Expected management | Currently route-accessible | Enroll eligible customer into Bachat |
| Bachat Collections `/bachat/collections` | `BachatCollectionPage.jsx` | Yes | Yes | Record/view Bachat daily collections |
| Daily Collections `/collections` | `DailyCollectionPage.jsx` | All | Assigned | Collection entry and daily state |
| Today Summary `/collections/today` | `TodayCollectionSummaryPage.jsx` | All | Scoped | Daily totals |
| Collection History `/collection-history` | `CollectionHistoryPage.jsx` | All | Scoped | Historical collection records |
| Pending Customers `/pending-customers` | `PendingCustomersPage.jsx` | All | Assigned | Customers with pending daily amounts |
| EMI Payments `/emi-payments` | `EMIPaymentPage.jsx` | All | Scoped | EMI payment recording/history |
| EMI Overdue `/emi-overdue` | `OverdueEMIPage.jsx` | All | Scoped | Overdue installment list |
| Penalties `/penalties` | `PenaltyDetailsPage.jsx` | All | Scoped | Daily/EMI/Bachat penalties |
| Notifications `/notifications` | `NotificationsPage.jsx` | Placeholder | Placeholder | Notifications are currently skipped/minimal |

### Admin-only tabs/routes

| Tab/route | Page | Responsibility |
|---|---|---|
| Add Customer `/customers/add` | `AddCustomerPage.jsx` | Create and assign customer |
| Edit Customer `/customers/:customerId/edit` | `EditCustomerPage.jsx` | Update identity, assignment and status |
| Loans `/loans` | `LoanPage.jsx` | List and create/manage loans |
| Loan Details `/loans/:loanId` | `LoanDetailsPage.jsx` | Loan schedule, state and EMI history |
| Reports `/reports` | `ReportsPage.jsx` | Aggregated operational/financial reporting |
| Register User `/register` | `RegisterPage.jsx` | Create admin/collector accounts |
| Settings `/settings` | `SettingsPage.jsx` | Application and Bachat rule configuration |

The sidebar is defined in `components/Sidebar.jsx`. Admin and collector navigation lists are separate. A collector sees My Customers instead of the admin Customers management flow and does not see Loans, Reports, Register User or Settings in the sidebar.

## 7. Module workflows

### Dashboard

Files:

- `DashboardPage.jsx`: overall dashboard UI.
- `ModuleDashboardPage.jsx`: module detail dashboards and enrollment flows.
- `DashboardContext.jsx` and `useDashboard.js`: dashboard state access.
- `dashboardService.js`: reads customers, Bachat, collections, loans, EMI, penalties and finance entries; derives totals.
- `DashboardCard.jsx`, `ChartsSection.jsx`, `CollectionTable.jsx`: presentation.

`Available Company Balance` is computed from module totals displayed by the dashboard. Admin results are global. Collector results should be constrained using their normalized `userId`; backend ownership enforcement remains incomplete for generic data.

### Customers

Files:

- `CustomersPage.jsx`: list, search, pagination and My Customers display.
- `AddCustomerPage.jsx`: loads collectors and area suggestions, uploads images and creates a customer.
- `EditCustomerPage.jsx`: loads and updates a customer.
- `CustomerDetailsPage.jsx`: identity and finance/module profile.
- `CustomerForm.jsx`: shared create/edit form and collector selection.
- `CustomerProfile.jsx`, `CustomerTable.jsx`, `CustomerCard.jsx`: display components.
- `customerService.js`: active UI customer operations.
- `cloudinaryService.js`: image validation, upload and optimized URL generation.

Active UI data flow:

```text
Customer page -> customerService -> dataClient -> /api/data/customers -> data_document
Collector list -> customerService -> /api/users/collectors -> app_users
Image -> cloudinaryService -> Cloudinary -> URL saved in customer JSON
```

Customer records include identity fields, address/area, KYC fields, Cloudinary URLs, status, assigned collector ID/name, search keywords and module flags. A collector’s list is filtered by `assignedCollectorId == loggedInUser.userId` in the frontend compatibility query.

Dedicated `CustomerController` also exists for relational `customer`, but it is not the primary path used by the current customer React service.

### Bachat

Frontend files:

- `ModuleDashboardPage.jsx`: Bachat dashboard/enrollment UI.
- `BachatCollectionPage.jsx`: collection workflow.
- `BachatCustomerProfilePage.jsx`: savings, pending, penalty and closure profile.
- `bachatService.js`: rules, enrollment, collection, penalty, closure and settlement calculations.
- `BachatTestingModeBanner.jsx`: admin testing-mode indicator.

Document collections used by the active UI include `bachatAccounts`, `bachatCollections`, `bachatPenalties`, `bachatClosures`, `bachatSummary`, `customerFinancials` and settings.

Typed backend files also exist:

- `BachatAccountController/Service/Repository`: account lifecycle.
- `BachatCollectionController/Service/Repository`: payments and history.
- `BachatClosureController/Service/Repository`: permanent closure/settlement.
- `BachatDashboardController/Service`: relational dashboard totals.
- `BachatProfileController/Service`: relational customer Bachat profile.
- `BachatCalculationService`: pending, savings, penalty, interest and reward calculations.

### Daily Collections

Files:

- `DailyCollectionPage.jsx`: daily collection working screen.
- `TodayCollectionSummaryPage.jsx`: today totals.
- `CollectionHistoryPage.jsx`: history and filters.
- `PendingCustomersPage.jsx`: unpaid/pending customers.
- `components/collections/*`: search, collection form, modal, stats, status and tables.
- `collectionService.js`: enrollment, account lookup, daily record creation, summaries and pending queries.

Core relationship:

```text
customer -> dailyCollectionAccount (one per customer)
dailyCollectionAccount -> dailyCollections (customer + date records)
dailyCollection -> dailyCollectionSummary
late/missed state -> penalties
```

Daily collection document IDs are commonly `${customerId}_${date}`, preventing duplicate daily entries for the same customer/date.

### Loans

Files:

- `LoanPage.jsx`: loan list/create management.
- `LoanDetailsPage.jsx`: loan detail and history.
- `CreateLoanPage.jsx`: additional creation screen present in source.
- `components/loans/LoanForm.jsx`, `LoanCalculator.jsx`, `LoanTable.jsx`, `LoanCard.jsx`, `LoanSummaryCards.jsx`.
- `loanService.js`: eligibility, creation, metrics, pending EMI and penalties.
- `utils/loan.js`: reusable loan calculations.

Core relationship:

```text
customer -> loanAccount
customer -> loans
loan -> emiPayments
overdue loan/EMI -> penalties
```

The admin UI owns loan creation/management. Collector access to related payment work must remain scoped to assigned customers.

### EMI payments and overdue

Files:

- `EMIPaymentPage.jsx`: payment entry/history.
- `OverdueEMIPage.jsx`: overdue list.
- `PendingEMIPage.jsx` and `PendingPaymentsPage.jsx`: supporting pages present in source but not directly routed in `AppRouter`.
- `paymentService.js`: EMI reads and payment transactions.
- `emiPaymentService.js`: currently minimal/legacy placeholder.
- `EMIPaymentForm.jsx`, `EMIHistoryTable.jsx`, `PendingEMITable.jsx`.

Payment creation updates the loan, loan account, EMI payment record and relevant penalty state through a compatibility batch/transaction.

### Penalties

Files:

- `PenaltyDetailsPage.jsx`: combined penalty UI.
- `penaltyService.js`: reads/filter penalties.
- `loanService.updateLoanPenalty`: EMI overdue penalty updates.
- `collectionService.js`: daily collection penalty state.
- `bachatService.js`: progressive Bachat penalties.

Penalty records use a type/source relationship to customer, loan, account or collection. Examples include IDs such as `daily_${customerId}` and `emi_${loanId}`.

### Fixed deposits

Files:

- `fdService.js`: reads an FD account by customer.
- FD information is surfaced through module/customer/dashboard views rather than a dedicated current route.

Relationship: `customerId -> fdAccounts`.

### Notifications

Files:

- `NotificationsPage.jsx`
- `NotificationDropdown.jsx`
- `notificationService.js`

Notifications were intentionally skipped during the migration. The current service returns an empty subscription and `markNotificationRead` performs no database action. The tab is a placeholder until implemented.

### Reports

- `ReportsPage.jsx` renders admin reporting.
- It consumes data derived from the module services/document collections.
- Backend report-specific controllers are not yet present.

### Settings

- `SettingsPage.jsx` provides admin settings UI.
- `bachatService.getBachatRulesSettings`, listener and save functions manage the Bachat rules settings document.
- Settings use `/api/data/settings/...`; there is no dedicated typed Settings controller yet.

## 8. Backend controllers and responsibility

### `AuthController` — `/api/auth`

| Method and path | Access | Responsibility |
|---|---|---|
| `POST /login` | Public | Authenticate username/email and password; issue JWT |
| `POST /register` | Admin | Create an app user |
| `POST /logout` | Authenticated | Revoke current JWT and audit logout |

### `UserController` — `/api/users`

| Method and path | Access | Responsibility |
|---|---|---|
| `GET /collectors` | Admin | Return active collectors ordered by name for assignment |

### `DataDocumentController` — `/api/data`

| Method and path | Access today | Responsibility |
|---|---|---|
| `GET /{collectionName}` | Authenticated | List JSON documents |
| `GET /{collectionName}/{documentId}` | Authenticated | Get one document |
| `PUT /{collectionName}/{documentId}` | Authenticated | Create/replace/merge a document |
| `DELETE /{collectionName}/{documentId}` | Authenticated | Delete a document |
| `POST /batch` | Authenticated | Apply multiple writes/deletes transactionally |

This controller is responsible for most active React data operations. It currently lacks per-collection role and ownership authorization; see `security.md`.

### `CustomerController` — `/api/customers`

| Method and path | Access | Responsibility |
|---|---|---|
| `POST /api/customers` | Admin | Create typed relational customer |
| `PUT /api/customers/{customerId}` | Admin | Update typed customer |
| `DELETE /api/customers/{customerId}` | Admin | Soft-delete/deactivate typed customer |
| `GET /api/customers/{customerId}` | Authenticated | Read typed customer |
| `GET /api/customers` | Authenticated | Search/filter/page/sort typed customers |
| `GET /api/customers/search` | Authenticated | Search typed customers |

### Bachat controllers

| Controller | Main routes | Responsibility |
|---|---|---|
| `BachatAccountController` | `/api/bachat/accounts` | Create, read, list, search, update, suspend and activate accounts |
| `BachatCollectionController` | `/api/bachat/collections`, `/api/bachat/accounts/{id}/collections` | Create/read/filter collection payments |
| `BachatClosureController` | `/api/bachat/closure/{accountId}` | Calculate/save/read permanent closure settlement |
| `BachatDashboardController` | `/api/bachat/dashboard` | Bachat relational aggregate metrics |
| `BachatProfileController` | `/api/bachat/profile/{customerId}` | Customer identity, account, metrics and recent collections |

Account creation/update/suspend/activate and closure are admin-only. Collection creation and reads allow admin/collector roles. Ownership checks must be completed for collector access.

## 9. Backend models

### Authentication models

`AppUser` -> `app_users`:

- `id` BIGINT auto-increment primary key
- `username`, `email`, `fullName`
- `passwordHash`
- `role`: `ADMIN` or `COLLECTOR`
- `status`: `ACTIVE` or `DISABLED`
- `createdAt`, `updatedAt`

DTOs:

- `LoginRequest`: username/email and password.
- `RegisterRequest`: username, email, password, name and role.
- `UserResponse`: safe user fields without password.
- `AuthResponse`: access token metadata and user.

### Typed customer models

`Customer` currently maps to singular `customer` and uses a UUID database primary key plus a business `customerId` such as `SBG0001`. It holds identity, shop, contact, KYC, photo, status, audit timestamps and creator ID.

- `CreateCustomerRequest`: validated customer creation fields.
- `UpdateCustomerRequest`: validated editable fields.
- `CustomerResponse`: UUID, business ID and public customer data.
- `CustomerStatus`: `ACTIVE`, `INACTIVE`.

### Typed Bachat models

- `BachatAccount`: UUID account; many-to-one Customer; account number, daily amount, dates, duration, reward, interest, status, creator/updater and remarks.
- `BachatCollection`: UUID payment; belongs to BachatAccount and Customer; collector/user relationship, date, amount, payment method and reference.
- `BachatClosure`: one closure settlement associated with an account/customer and closing user.
- `BachatAccountStatus`: `ACTIVE`, `SUSPENDED`, `PERMANENTLY_CLOSED`.
- `PaymentMethod`: `CASH`, `UPI`, `BANK_TRANSFER`, `CHEQUE`, `OTHER`.

Request/response DTOs keep controllers separate from entities and validate amounts, dates and required identifiers.

### Generic document model

`DataDocument` maps to `data_document` with a composite ID:

- `collection_name`
- `document_id`
- `payload` JSON stored as LONGTEXT
- `created_at`
- `updated_at`

The API injects an `id` into returned JSON. `DataWriteRequest` carries `data` and `merge`; `BatchOperation` carries set/delete operations.

## 10. MySQL tables and relationships

### Enforced relational foreign keys

```text
app_users (1)
  ├──< bachat_account.created_by
  ├──< bachat_account.updated_by
  ├──< bachat_collection.collector_id
  └──< bachat_collection.created_by

customer (1)
  ├──< bachat_account.customer_id
  └──< bachat_collection.customer_id

bachat_account (1)
  └──< bachat_collection.bachat_account_id
```

Application associations for closure are defined through JPA/model fields and should be verified against the live schema after migrations.

### Document-style logical relationships

Documents do not use MySQL foreign keys. They relate by stored IDs:

```text
app_users.id
  -> customers.assignedCollectorId
  -> collections.collectorId
  -> loans.collectorId
  -> payments.collectorId

customers.customerId
  -> dailyCollectionAccounts.customerId
  -> dailyCollections.customerId
  -> bachatAccounts.customerId
  -> bachatCollections.customerId
  -> bachatPenalties.customerId
  -> bachatClosures.customerId
  -> customerFinancials.customerId
  -> loans.customerId
  -> loanAccounts.customerId
  -> emiPayments.customerId
  -> fdAccounts.customerId
  -> penalties.customerId

loans.loanId
  -> emiPayments.loanId
  -> penalties.sourceId
```

Because these relationships are JSON values rather than foreign keys, services must validate references and ownership explicitly.

### Important naming/migration warning

The live schema can contain similarly named tables:

- `customer` — typed JPA customer table, currently referenced by typed Bachat foreign keys.
- `customers` — plural relational table from another migration path.
- `data_document` rows where `collection_name = 'customers'` — active JSON customer documents used by the React compatibility service.
- Similar singular/plural pairs exist for Bachat and other modules.

Do not drop or rename singular tables only by name. First migrate JPA entity mappings and foreign keys, reconcile data, update services, run tests, and then remove obsolete tables. Hibernate `ddl-auto=update` may recreate a mapped table after restart.

## 11. Frontend file responsibility reference

### Application and routing

| File | Responsibility |
|---|---|
| `main.jsx` | React entry point |
| `App.jsx` | Root application composition |
| `routes/AppRouter.jsx` | All route definitions and lazy pages |
| `routes/ProtectedRoute.jsx` | Authentication/role navigation guard |
| `routes/routePreload.js` | Lazy import registry and route preloading |
| `layouts/DashboardLayout.jsx` | Sidebar/navbar/outlet layout |
| `components/Sidebar.jsx` | Role-specific module navigation and logout |
| `components/Navbar.jsx` | Header and current-user display |

### State and reusable hooks

| File | Responsibility |
|---|---|
| `context/AuthContext.jsx` | Current session/user and auth actions |
| `hooks/useAuth.js` | Auth context consumer |
| `context/DashboardContext.jsx` | Dashboard state provider |
| `hooks/useDashboard.js` | Dashboard state consumer |
| `hooks/useDebouncedValue.js` | Delayed search input |
| `hooks/usePagination.js` | Reusable client pagination |

### Service layer

| File | Responsibility |
|---|---|
| `apiClient.js` | API base URL, bearer header, response/error handling, browser session storage |
| `authService.js` | Login, logout, registration and user normalization |
| `authState.js` | Compatibility representation of current auth user |
| `dataClient.js` | Firebase-like API translated to Spring `/api/data` calls |
| `dataUtils.js` | Collection names, roles, money/date/search helpers and module flags |
| `customerService.js` | Customer CRUD/search/filter and active collector lookup |
| `cloudinaryService.js` | Validate/upload/transform customer images |
| `storageService.js` | Compatibility customer photo upload wrapper |
| `bachatService.js` | Bachat rules, calculations, accounts, collections, penalties and closure |
| `collectionService.js` | Daily accounts, collections, history, pending and summaries |
| `loanService.js` | Loan eligibility, creation, metrics, overdue and penalty handling |
| `paymentService.js` | EMI payment creation and history |
| `penaltyService.js` | Penalty queries |
| `fdService.js` | FD account lookup |
| `dashboardService.js` | Cross-module totals and finance synchronization |
| `notificationService.js` | Current notification placeholder |

## 12. Backend file responsibility reference

### Core/security/configuration

| File | Responsibility |
|---|---|
| `DailyCollectionApplication.java` | Spring Boot entry point |
| `SecurityConfig.java` | Stateless security chain, public routes, CORS, headers, 401/403 handling |
| `JwtAuthenticationFilter.java` | Authenticate each bearer-token request |
| `JwtService.java` | Create and parse signed JWT access tokens |
| `CurrentUserPrincipal.java` | Authenticated user identity and authorities |
| `CurrentUserDetailsService.java` | Load users for Spring authentication |
| `PasswordConfig.java` | BCrypt encoder strength 12 |
| `TokenRevocationService.java` | Hash, save and check revoked JWTs |
| `AuthorizationSupport.java` | Shared authorization helper logic |
| `BootstrapAdminConfig.java` | Create configured initial administrator when enabled |
| `RequestIdFilter.java` | Request correlation ID |
| `HttpRequestLoggingFilter.java` | Request logging |
| `OpenApiConfig.java` | API documentation metadata |
| `GlobalExceptionHandler.java` | Convert exceptions into consistent JSON errors |

### Layer naming convention

For each typed module:

- `controller`: HTTP route, validation, status and authorization.
- `dto`: request/response contract; prevents exposing persistence objects directly.
- `service`: transaction and business rules.
- `repository`: JPA database queries.
- `entity`: table mapping and relationships.

## 13. Configuration

Important environment-backed properties:

| Setting | Default/development value | Purpose |
|---|---|---|
| `VITE_API_BASE_URL` | `http://localhost:8081/api` | Frontend API origin |
| `DB_URL` | MySQL localhost `daily_collection` | JDBC URL |
| `DB_USERNAME` | `root` | Database user; replace in production |
| `DB_PASSWORD` | `root` | Database password; replace in production |
| `APP_JWT_ISSUER` | `daily-collection` | Required JWT issuer |
| `APP_JWT_SECRET` | development default | JWT HMAC secret; must be replaced |
| `APP_JWT_ACCESS_TTL_MINUTES` | `60` | Access-token lifetime |
| `APP_CORS_ALLOWED_ORIGINS` | localhost Vite origins | Browser origins allowed by CORS |
| `APP_BOOTSTRAP_ADMIN_ENABLED` | `true` | Development bootstrap admin switch |
| `APP_BOOTSTRAP_ADMIN_*` | development defaults | Initial admin identity/credentials |

Cloudinary service code expects Vite environment configuration for cloud name and unsigned upload preset. Never commit production credentials.

Note: `application.properties` currently declares `server.port=8081`, while the frontend default expects port `8081`. Local runs have used a Spring command-line override. Align these values for a stable developer workflow.

## 14. Running the project

Prerequisites:

- Java 21
- Maven
- Node.js/npm compatible with Vite 8
- MySQL running locally
- Cloudinary configuration for uploads

Backend:

```powershell
cd backend
mvn.cmd spring-boot:run "-Dspring-boot.run.arguments=--server.port=9090"
```

Frontend:

```powershell
cd frontend
npm.cmd install
npm.cmd run dev
```

Verification:

```powershell
cd backend
mvn.cmd test

cd ..\frontend
npm.cmd run lint
npm.cmd run build
```

## 15. Current known limitations

- Most modules still use the generic JSON-document controller instead of dedicated typed controllers.
- `/api/data/**` is authenticated but lacks complete per-role/per-record authorization.
- Collector ownership filtering is partly frontend-based and must be enforced by the backend.
- Singular/plural relational tables and JSON collections overlap during migration.
- Notifications are intentionally not implemented yet.
- Forgot-password/reset-password is intentionally skipped.
- Only an access token exists; there is no refresh-token flow.
- Browser token storage is exposed to JavaScript and therefore depends strongly on XSS prevention.
- Reports, settings, loans, EMI, penalties, FD and daily collections do not all have dedicated typed Spring controllers yet.
- Real-time updates were intentionally removed; users refresh/reload data.

## 16. Recommended completion order

1. Lock down or replace `/api/data/**` with typed module controllers.
2. Enforce collector assignment from the authenticated principal on every backend read/write.
3. Choose one canonical table/model per module and migrate data safely.
4. Complete typed controllers for Daily Collection, Loans, EMI, Penalties, FD, Dashboard, Reports and Settings.
5. Add database foreign keys after canonical schemas are finalized.
6. Add integration/security tests for admin and multiple collectors.
7. Externalize all production secrets and use a restricted MySQL account.
8. Implement global frontend handling for expired/revoked JWTs.
9. Implement notifications only when it becomes a requirement.
10. Add backup, audit, monitoring and operational documentation before production deployment.

## Run with Docker

Original project by Gaurav Kadam. Extended by Gitesh Shewale (Docker setup).

Requires Docker Desktop. Copy .env.example to .env, edit the values, then run: docker compose up --build

- Frontend: http://localhost:5173
- Backend API: http://localhost:8081
