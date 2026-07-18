# Spring Boot Backend: Working Features

This file records features that are currently implemented in `backend/`. The verification status is based on the Maven test run performed on **18 July 2026**.

## Technology and runtime

- Spring Boot 3.5.15 with Java 21.
- Spring Web, Spring Data JPA, Spring Security, Bean Validation, and Lombok.
- Stateless JWT authentication using JJWT.
- H2 in-memory database configured in MySQL compatibility mode for the current local runtime.
- MySQL JDBC driver is included for a future/external MySQL configuration.
- OpenAPI and Swagger UI dependencies and configuration are present.
- The backend runs on port `8080`.

## Authentication and security

- User registration: `POST /api/auth/register`.
- User login: `POST /api/auth/login`.
- Login returns a signed JWT access token.
- JWT parsing and authenticated-user resolution are implemented and tested.
- All endpoints except login, registration, and Swagger/OpenAPI require authentication.
- Role-based authorization supports `ADMIN` and `COLLECTOR` access rules.
- Password hashing is configured through Spring Security.
- Stateless sessions, CORS, CSRF disabling for the API, security headers, JSON `401` responses, and JSON `403` responses are configured.
- A bootstrap administrator can be created from application properties.

## Customer management

- Create a customer with a generated business customer ID.
- Update customer details.
- Soft-delete/deactivate a customer instead of removing its database record.
- Fetch a customer by customer ID.
- List customers with status/search filters, pagination, and sorting.
- Search customers by query.
- Validate Indian mobile numbers, alternate mobile numbers, Aadhaar numbers, PAN numbers, field lengths, and required fields.
- Reject duplicate primary mobile numbers in the service implementation.
- Customer create, update, and deactivate operations are restricted to `ADMIN`.
- Customer reads are available to authenticated users.

Customer endpoints:

| Method | Endpoint | Behavior |
| --- | --- | --- |
| `POST` | `/api/customers` | Create customer |
| `PUT` | `/api/customers/{customerId}` | Update customer |
| `DELETE` | `/api/customers/{customerId}` | Deactivate customer |
| `GET` | `/api/customers/{customerId}` | Get customer details |
| `GET` | `/api/customers` | Filtered and paginated customer list |
| `GET` | `/api/customers/search` | Search customers |

## Bachat account management

- Create Bachat accounts with generated account numbers and calculated expected end dates.
- Fetch, list, filter, search, paginate, and sort accounts.
- Update account details.
- Suspend and reactivate accounts.
- Prevent a customer from having multiple active accounts.
- Prevent re-enrollment after permanent closure.
- Prevent changes to financial terms after the first collection while still allowing remarks to be updated.
- Prevent permanently closed accounts from being modified.
- Account creation and mutation are restricted to `ADMIN`; reads are allowed for `ADMIN` and `COLLECTOR`.

Account endpoints:

| Method | Endpoint | Behavior |
| --- | --- | --- |
| `POST` | `/api/bachat/accounts` | Create an account |
| `GET` | `/api/bachat/accounts/{id}` | Get an account |
| `GET` | `/api/bachat/accounts` | List/filter accounts |
| `GET` | `/api/bachat/accounts/search` | Search accounts |
| `PUT` | `/api/bachat/accounts/{id}` | Update an account |
| `PATCH` | `/api/bachat/accounts/{id}/suspend` | Suspend an account |
| `PATCH` | `/api/bachat/accounts/{id}/activate` | Reactivate an account |

## Bachat collections

- Record actual collection amounts, including partial and advance payments, without artificial distribution.
- Reject collections for suspended accounts.
- Retrieve an individual collection.
- List collections with customer query, account, collector, and date-range filters.
- Retrieve paginated collection history for an account.
- Collection creation and reads are available to `ADMIN` and `COLLECTOR`.

Collection endpoints:

| Method | Endpoint | Behavior |
| --- | --- | --- |
| `POST` | `/api/bachat/collections` | Record a collection |
| `GET` | `/api/bachat/collections/{id}` | Get a collection |
| `GET` | `/api/bachat/collections` | Filtered collection list |
| `GET` | `/api/bachat/accounts/{id}/collections` | Account collection history |

## Bachat calculations and settlement

- Calculate current savings from actual collection records.
- Calculate pending savings from the account start date while excluding the current day.
- Prevent pending amounts from becoming negative.
- Calculate missed months from complete 30-day expected-payment periods.
- Calculate penalties with the configured cumulative progressive multiplier.
- Calculate interest from actual savings after the eligibility period.
- Award the configured reward only when both duration and payment requirements are complete.
- Calculate settlement as savings plus eligible interest and reward without deducting pending savings.
- Close an active account and persist a calculation snapshot.
- Reject closure of an account that is not active.

Closure endpoints:

| Method | Endpoint | Behavior |
| --- | --- | --- |
| `POST` | `/api/bachat/closure/{accountId}` | Close and settle an account |
| `GET` | `/api/bachat/closure/{accountId}` | Get closure details |

## Dashboard and customer profile

- Aggregated Bachat dashboard values, pending-account information, top pending customers, and recent collections.
- Consolidated Bachat customer profile assembled from account, collection, closure, and calculated-value sources.

Read endpoints:

| Method | Endpoint | Behavior |
| --- | --- | --- |
| `GET` | `/api/bachat/dashboard` | Bachat dashboard summary |
| `GET` | `/api/bachat/profile/{customerId}` | Consolidated customer Bachat profile |

## API reliability and diagnostics

- Bean-validation errors are returned in a structured JSON error response.
- Malformed requests, authentication failures, conflicts, database errors, missing resources, business errors, and unexpected errors are handled centrally.
- Every response receives an `X-Request-ID`; a safe client-provided request ID is preserved and an unsafe one is replaced.
- Request audit support and request logging filters are implemented.
- Pagination and sorting are supported on the principal list endpoints.

## Verification result

Running `mvn test` executed **31 tests**:

- **29 tests passed**, covering JWT, request IDs, Bachat accounts, collections, calculations, closure, dashboard/profile aggregation, and customer soft deletion.
- **2 customer tests did not pass** because `CustomerServiceTest` still constructs the old 8-field `CreateCustomerRequest`, while the implemented request record now contains 10 fields (`photoUrl` and `notes` were added).
- Therefore, the Bachat and infrastructure behaviors above are test-confirmed. Customer endpoints are implemented, but the outdated customer test fixture must be updated before the complete Maven suite is green.

## Current limitations

- The full Maven test suite is not green due to the outdated customer test fixture described above.
- The current active datasource is an in-memory H2 database, so data is lost when the backend stops.
- The committed application properties contain development bootstrap credentials and a development JWT secret; these must be replaced with environment-provided values before production use.
- Loan, EMI, notification, and general daily-collection Spring Boot modules are not present in the backend yet, even though corresponding frontend screens/services exist. They are intentionally not listed as working backend features.
