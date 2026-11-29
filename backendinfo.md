# Daily Collection Backend - Complete Interview Guide

This document explains the backend as it exists in this repository. It is written for interview revision: architecture, request flow, annotations, security, endpoints, database tables, business rules, and important limitations.

> Current configuration: Java 21, Spring Boot 3.5.15, port `8081`, MySQL, Hibernate `ddl-auto=update`. The backend currently implements authentication, users, customers, Bachat, auditing, and a generic JSON data API. Loan/EMI/notification screens exist in the frontend but do not have typed Spring Boot modules.

## 1. Technology stack

| Technology | Why it is used |
| --- | --- |
| Java 21 | Backend programming language |
| Spring Boot | Application startup, auto-configuration, dependency injection |
| Spring Web MVC | REST controllers, URL mapping, JSON request/response handling |
| Spring Data JPA | Repository abstraction and database access |
| Hibernate | JPA implementation; maps Java entities to MySQL tables |
| Spring Security | Authentication, authorization, filters, password handling |
| Bean Validation | Validates DTO fields before business logic runs |
| JJWT | Creates and verifies signed JWT access tokens |
| MySQL | Current persistent relational database |
| H2 | Runtime dependency, mainly useful for tests/local alternatives; not the current default datasource |
| Lombok | Generates getters, setters, constructors, and logger fields |
| Springdoc OpenAPI | Generates OpenAPI specification and Swagger UI |
| Maven | Dependency management, compilation, and tests |

## 2. Package structure and responsibility

```text
com.dailycollection
|-- auth        login, registration, users, roles and status
|-- bachat      accounts, collections, calculations, closure, dashboard, profile
|-- customer    customer CRUD and search
|-- data        generic JSON document storage used by migrated frontend modules
|-- security    JWT, principal, filter chain, password encoder, revocation
|-- config      request ID, logging, OpenAPI, bootstrap admin
|-- common      response wrappers, pagination and audit log
|-- exception   custom exceptions and centralized error handling
`-- util        request-scoped helper functions
```

The usual dependency direction is:

```text
HTTP request
  -> servlet filters
  -> Spring Security
  -> controller
  -> request DTO validation
  -> service/business rules and transaction
  -> repository
  -> Hibernate/JPA
  -> MySQL
  -> response DTO/JSON
```

### Why layers are separated

- Controller handles HTTP details, not database rules.
- DTO defines the API contract and validation.
- Service contains business rules and transaction boundaries.
- Repository contains database queries.
- Entity represents stored relational data.
- Response DTO prevents returning JPA entities and sensitive/internal fields directly.

## 3. Application startup

`DailyCollectionApplication` has `@SpringBootApplication` and calls `SpringApplication.run(...)`.

`@SpringBootApplication` combines:

- `@Configuration`: the class may define Spring configuration.
- `@EnableAutoConfiguration`: Spring Boot configures web, JPA, security, Jackson, etc. from dependencies and properties.
- `@ComponentScan`: scans `com.dailycollection` and child packages for beans.

At startup Spring creates beans, configures the datasource, lets Hibernate update the schema, builds the security filter chain, and optionally creates the bootstrap administrator through an `ApplicationRunner` bean.

## 4. Complete request flow

Example: `POST /api/bachat/collections`.

1. The request reaches port `8081`.
2. `RequestIdFilter` accepts a safe `X-Request-ID` or generates one, stores it as a request attribute, adds it to the response, and puts it in logging context.
3. `HttpRequestLoggingFilter` records request method, URI, response status, duration, and request ID.
4. CORS checks whether the browser origin is allowed.
5. `JwtAuthenticationFilter` reads `Authorization: Bearer <token>`.
6. It hashes the token and checks `revoked_token`.
7. `JwtService` validates the HMAC signature, issuer, and expiration, then extracts the user ID from `sub`.
8. The filter reloads `AppUser` from the database. If ACTIVE, it creates `CurrentUserPrincipal` and stores authentication in `SecurityContextHolder`.
9. `@PreAuthorize` checks for `ADMIN` or `COLLECTOR`.
10. Jackson converts JSON into `CreateBachatCollectionRequest`.
11. `@Valid` applies field validation. Invalid input goes directly to `GlobalExceptionHandler`.
12. The controller takes the actor from Spring `Authentication`; the ignored `collectorId` JSON field cannot be trusted as identity.
13. `BachatCollectionService` verifies user/account state and executes the business operation inside a transaction.
14. A Spring Data repository loads/saves entities; Hibernate creates SQL for MySQL.
15. The saved entity is converted to a response DTO and serialized as JSON.

## 5. Annotations used in this project

### Spring core/configuration

| Annotation | Meaning in this project |
| --- | --- |
| `@SpringBootApplication` | Main application entry point and automatic configuration |
| `@Configuration` | Class defines application configuration/beans |
| `@Bean` | Return value is registered in the Spring container, e.g. encoder or filter chain |
| `@Component` | General Spring-managed class, including filters/helpers |
| `@Service` | Business-logic bean |
| `@ConfigurationProperties(prefix=...)` | Maps application properties into typed records |
| `@EnableConfigurationProperties` | Enables those typed property records |
| `@Validated` | Activates validation on configuration or controller method parameters |
| `@Order` | Defines filter ordering; request ID runs before request logging |
| `@Override` | Java annotation showing a superclass/interface method implementation |

### Web MVC

| Annotation | Meaning |
| --- | --- |
| `@RestController` | Controller methods return response bodies, usually JSON |
| `@RestControllerAdvice` | Global cross-controller exception handling |
| `@RequestMapping` | Common base path for a controller |
| `@GetMapping` | Maps HTTP GET |
| `@PostMapping` | Maps HTTP POST |
| `@PutMapping` | Maps HTTP PUT |
| `@PatchMapping` | Maps HTTP PATCH |
| `@DeleteMapping` | Maps HTTP DELETE |
| `@RequestBody` | Converts JSON body into a Java DTO |
| `@PathVariable` | Reads a value embedded in the URL |
| `@RequestParam` | Reads a query-string parameter |
| `@RequestHeader` | Reads an HTTP header |
| `@ResponseStatus` | Selects status such as 201 or 204 |
| `@DateTimeFormat` | Converts an ISO date query parameter into `LocalDate` |
| `@ExceptionHandler` | Maps an exception type to an error response method |

### Security

| Annotation | Meaning |
| --- | --- |
| `@EnableWebSecurity` | Enables Spring Security web integration |
| `@EnableMethodSecurity` | Enables annotations such as `@PreAuthorize` |
| `@PreAuthorize("hasRole('ADMIN')")` | Allows only authority `ROLE_ADMIN` |
| `@PreAuthorize("hasAnyRole(...)")` | Allows either listed role |
| `@AuthenticationPrincipal` | Injects the authenticated `CurrentUserPrincipal` |

`hasRole('ADMIN')` automatically checks for the `ROLE_` prefix. `CurrentUserPrincipal.getAuthorities()` creates `ROLE_ADMIN` or `ROLE_COLLECTOR`.

### Transactions and repositories

| Annotation | Meaning |
| --- | --- |
| `@Transactional` | One atomic unit of work; runtime failure rolls it back |
| `@Transactional(readOnly=true)` | Read transaction; communicates intent and may allow optimization |
| `@Query` | Custom JPQL or native SQL query |
| `@Param` | Binds a named repository-query parameter |

Repository interfaces extend `JpaRepository<Entity, IdType>`. Spring generates implementations at runtime for methods such as `findById`, `save`, `existsBy...`, pagination, sorting, and derived queries.

### JPA/Hibernate entity mapping

| Annotation | Meaning |
| --- | --- |
| `@Entity` | Persistent JPA class |
| `@Table` | Database table name |
| `@Id` | Primary-key field |
| `@GeneratedValue` | Database/Hibernate generates the key |
| `@UuidGenerator` | Hibernate UUID generator |
| `@Column` | Column name, nullability, size, precision, update behavior |
| `@Enumerated(EnumType.STRING)` | Stores readable enum text instead of ordinal number |
| `@ManyToOne` | Many rows refer to one parent row |
| `@JoinColumn` | Foreign-key column |
| `@IdClass` | Composite primary key represented by another class |
| `@Lob` | Large text/binary value; here it stores JSON payload text |
| `@PrePersist` | Lifecycle method before first INSERT |
| `@PreUpdate` | Lifecycle method before UPDATE |

`FetchType.LAZY` means a related entity is loaded only when accessed inside a valid persistence context. `optional=false` and `nullable=false` mean the relationship/value is required. `updatable=false` makes a column immutable through Hibernate updates.

### Bean Validation

| Annotation | What it validates |
| --- | --- |
| `@Valid` | Recursively validates a request object/nested object |
| `@NotNull` | Value cannot be null |
| `@NotBlank` | String cannot be null, empty, or whitespace |
| `@Size` | String/list size boundaries |
| `@Pattern` | Regular-expression format such as mobile, PAN, Aadhaar |
| `@Email` | Email syntax |
| `@Min` | Minimum integral number |
| `@Max` | Maximum integral number, used to cap request values such as page size |
| `@Positive` | Number must be greater than zero |
| `@PositiveOrZero` | Number must be zero or positive |
| `@DecimalMin` | Decimal minimum, used for money/rates |
| `@Digits` | Maximum integer and fractional digits |

### Jackson and Lombok

| Annotation | Meaning |
| --- | --- |
| `@JsonIgnoreProperties(value="collectorId")` | Ignores client-supplied collector identity in collection creation |
| `@Getter`, `@Setter` | Lombok generates accessors |
| `@NoArgsConstructor` | Generates the empty constructor required by JPA |
| `@RequiredArgsConstructor` | Generates constructor injection for final fields |
| `@Slf4j` | Generates a logger named `log` |

Java `record` DTOs are immutable data carriers. They reduce boilerplate and clearly define request/response shapes.

## 6. Authentication and JWT security

### Login

1. `POST /api/auth/login` receives username-or-email and password.
2. `AuthenticationManager` delegates to `DaoAuthenticationProvider`.
3. `CurrentUserDetailsService` finds the user by username or email.
4. BCrypt compares the submitted password with `app_users.password_hash`.
5. Only an ACTIVE user is accepted.
6. `JwtService` signs and returns a JWT; `LOGIN_SUCCESS` is audited.

The password is never decrypted. BCrypt is a one-way adaptive hash. Registration uses strength 12.

### JWT structure

| Claim | Value |
| --- | --- |
| `iss` | Configured issuer, default `daily-collection` |
| `sub` | Database user ID |
| `username` | Username |
| `role` | ADMIN or COLLECTOR |
| `iat` | Issued time |
| `exp` | Expiration time |

The default lifetime is 60 minutes. There is no refresh-token implementation.

### Every protected request

The filter verifies token signature, issuer, expiration, and revocation, then reloads the database user. Reloading is important: changing a user to disabled prevents further access even if an old token has not expired.

Invalid tokens are caught and the security context is cleared. Because protected routes require authentication, Spring returns structured `401 Unauthorized`. An authenticated user with the wrong role gets `403 Forbidden`.

### Logout/revocation

`POST /api/auth/logout` calculates SHA-256 of the access token and stores only that 64-character hash with expiry/revocation time. Future requests hash their bearer token and compare it with this table. Raw JWTs are not stored. Expired rows are deleted when another logout occurs.

### Security filter chain

- Stateless sessions: no server-side HTTP session.
- CSRF disabled: appropriate while authentication is exclusively a bearer header, not a cookie.
- CORS only allows configured frontend origins and selected headers/methods.
- Frame embedding is denied.
- Content-type sniffing protection is enabled.
- HSTS is configured for HTTPS responses.
- JWT filter runs before `UsernamePasswordAuthenticationFilter`.
- Public: login and Swagger/OpenAPI.
- Everything else: authenticated by default.

### Security limitations to say honestly in an interview

- `/api/data/**` is available to every authenticated user and has no operation-level/ownership policy.
- Customer read APIs have no explicit role/assignment rule beyond authentication.
- Role checks do not by themselves enforce that a collector owns a requested customer/account.
- The JWT filter currently prints the authorization header and raw token with `System.out.println`; tokens must never be logged in production.
- Default configuration contains development JWT/bootstrap/database credentials; production must supply secrets through environment variables.
- Swagger is publicly permitted by the filter chain.
- No refresh token, login throttling, scheduled revocation cleanup, or full financial audit trail exists.

## 7. Roles and authorization

| Role | Intended capability |
| --- | --- |
| `ADMIN` | Register users, manage customers/accounts, suspend/activate accounts, close accounts, read all data |
| `COLLECTOR` | Read allowed Bachat/customer data and record collections |

Authentication answers **who are you?** Authorization answers **are you allowed to do this?** Ownership authorization answers **are you allowed to access this particular record?** The first two are implemented; the third is incomplete.

## 8. Endpoint reference

All paths below are relative to `http://localhost:8081`. Send `Authorization: Bearer <JWT>` except for login.

### Auth and users

| Method | Endpoint | Access | Purpose |
| --- | --- | --- | --- |
| POST | `/api/auth/login` | Public | Authenticate and return access token/user |
| POST | `/api/auth/register` | ADMIN | Create an ACTIVE user; default role COLLECTOR |
| POST | `/api/auth/logout` | Authenticated | Revoke current access token |
| GET | `/api/users/collectors` | ADMIN | List active collectors |

### Customers

| Method | Endpoint | Access | Purpose |
| --- | --- | --- | --- |
| POST | `/api/customers` | ADMIN | Create customer and generated business ID |
| PUT | `/api/customers/{customerId}` | ADMIN | Update customer |
| DELETE | `/api/customers/{customerId}` | ADMIN | Soft-delete by changing status |
| GET | `/api/customers/{customerId}` | Authenticated | Fetch by business ID |
| GET | `/api/customers` | Authenticated | Filter/paginate/sort list |
| GET | `/api/customers/search` | Authenticated | Search customers |

List parameters include `search`, `status`, `page`, `size`, `sortBy`, and `sortDir`. Search has `query` plus similar paging/filter parameters.

### Bachat accounts

| Method | Endpoint | Access | Purpose |
| --- | --- | --- | --- |
| POST | `/api/bachat/accounts` | ADMIN | Enroll customer |
| GET | `/api/bachat/accounts/{id}` | ADMIN/COLLECTOR | Get account |
| GET | `/api/bachat/accounts` | ADMIN/COLLECTOR | Filter/paginate accounts |
| GET | `/api/bachat/accounts/search` | ADMIN/COLLECTOR | Search account/customer |
| PUT | `/api/bachat/accounts/{id}` | ADMIN | Update permitted fields |
| PATCH | `/api/bachat/accounts/{id}/suspend` | ADMIN | Suspend |
| PATCH | `/api/bachat/accounts/{id}/activate` | ADMIN | Reactivate |

Account state values are `ACTIVE`, `SUSPENDED`, and `PERMANENTLY_CLOSED`.

### Bachat collections

| Method | Endpoint | Access | Purpose |
| --- | --- | --- | --- |
| POST | `/api/bachat/collections` | ADMIN/COLLECTOR | Record actual payment |
| GET | `/api/bachat/collections/{id}` | ADMIN/COLLECTOR | Get collection |
| GET | `/api/bachat/collections` | ADMIN/COLLECTOR | Filter collection list |
| GET | `/api/bachat/accounts/{id}/collections` | ADMIN/COLLECTOR | Account history |

Filters include customer query, account ID, collector ID, date range, page, size, and sorting. Payment methods are `CASH`, `UPI`, `BANK_TRANSFER`, `CHEQUE`, and `OTHER`.

### Closure, dashboard and profile

| Method | Endpoint | Access | Purpose |
| --- | --- | --- | --- |
| POST | `/api/bachat/closure/{accountId}` | ADMIN | Calculate and persist final closure snapshot |
| GET | `/api/bachat/closure/{accountId}` | ADMIN/COLLECTOR | Get closure |
| GET | `/api/bachat/dashboard` | ADMIN/COLLECTOR | Aggregated dashboard, optional `asOfDate` |
| GET | `/api/bachat/profile/{customerId}` | ADMIN/COLLECTOR | Consolidated profile, optional `asOfDate` |

### Generic data API

| Method | Endpoint | Access | Purpose |
| --- | --- | --- | --- |
| GET | `/api/data/{collectionName}` | Authenticated | List JSON documents |
| GET | `/api/data/{collectionName}/{documentId}` | Authenticated | Get JSON document |
| PUT | `/api/data/{collectionName}/{documentId}` | Authenticated | Create/replace/merge JSON document |
| DELETE | `/api/data/{collectionName}/{documentId}` | Authenticated | Delete document, returns 204 |
| POST | `/api/data/batch` | Authenticated | Apply multiple operations in one transaction |

## 9. Database tables and relationships

Hibernate creates/updates these tables from entity metadata. There are no explicit SQL migration files in the project.

### `app_users`

| Column | Type/meaning |
| --- | --- |
| `id` | BIGINT auto-increment primary key |
| `username` | required, max 80 |
| `email` | required, max 160 |
| `password_hash` | BCrypt hash |
| `full_name` | required, max 160 |
| `role` | ADMIN/COLLECTOR string |
| `status` | ACTIVE/DISABLED string |
| `created_at`, `updated_at` | UTC timestamps |

Uniqueness of username/email is checked in service logic/repository methods; the entity itself does not declare unique constraints.

### `customer`

UUID primary key plus business `customer_id`, name/shop/owner, mobile numbers, address, Aadhaar, PAN, photo URL, status, timestamps, creator user ID, and notes. DELETE is soft deletion: status changes instead of removing the row.

### `bachat_account`

UUID primary key; foreign keys to customer and creating/updating users; generated account number; daily amount; dates; duration; reward and interest configuration; status; timestamps; remarks.

Relationship: one customer can have many historical accounts, but business rules allow only one active account and prevent re-enrollment after permanent closure.

### `bachat_collection`

UUID primary key; foreign keys to account, customer, collector, and creator; collection date/amount; payment method; transaction reference; remarks; created timestamp. These fields are designed as immutable (`updatable=false`). One account has many collection rows.

### `bachat_closure`

UUID primary key; unique account ID; customer ID; closure date; frozen savings, penalty, interest, reward, and settlement values; remarks; closed-by user ID; timestamp. It is a historical calculation snapshot, so later formula/config changes do not alter the recorded settlement.

### `revoked_token`

Primary key `token_hash` (SHA-256, 64 hex characters), `expires_at`, and `revoked_at`.

### `audit_log`

UUID primary key, optional user ID, username, action, created timestamp. Current actions include login success/failure, logout, and user registration.

### `data_document`

Composite primary key (`collection_name`, `document_id`), JSON payload stored as LONGTEXT, and timestamps. It is schemaless application data inside a relational table.

### Relationship overview

```text
app_users 1 ----< bachat_account (created_by, updated_by)
app_users 1 ----< bachat_collection (collector_id, created_by)
customer  1 ----< bachat_account
customer  1 ----< bachat_collection
bachat_account 1 ----< bachat_collection
bachat_account 1 ---- 0..1 bachat_closure (logical ID relationship)
```

## 10. Main business rules

### Customer

- Generates a business ID like the sequence used by the repository query.
- Rejects duplicate primary mobile number.
- Validates Indian mobile, Aadhaar, PAN, lengths, and required values.
- Update preserves identity/timestamps as designed.
- Delete changes status to inactive instead of physical deletion.

### Bachat account

- Customer must exist.
- Account number is generated.
- Expected end date is calculated from start date and duration.
- A customer cannot have two active accounts.
- Permanently closed customers cannot re-enroll.
- After the first collection, financial plan terms cannot be changed; remarks may still change.
- Suspended account can be reactivated; closed account cannot.

### Collection

- Amount must be positive with at most two decimals.
- Records the actual amount; partial and advance payments are allowed.
- Suspended/closed accounts cannot accept normal collection.
- Actor is derived from authenticated identity, not a client-chosen collector ID.

### Calculation formulas

Let `dailyAmount = D`, actual collection total through the date = `S`.

- Current savings: sum of actual collection amounts through `asOfDate`.
- Expected amount: `D × expected days`, capped at plan end date and excluding today.
- Pending: `max(expected amount - S, 0)`.
- Monthly expected: `D × 30`.
- Missed months: `floor(pending / monthly expected)`.
- Monthly penalty: `monthly expected × 2%`.
- Progressive cumulative multiplier for `n` missed months: `1 + n(n-1)/2`.
- Penalty: monthly penalty × cumulative multiplier.
- Interest after eligibility: `S × interestPercentage / 100`.
- Reward: configured reward only when duration is complete and full plan amount was paid.
- Settlement: `max(S + interest + reward - penalty, 0)`.

All money is rounded to two decimals using `RoundingMode.HALF_UP`.

## 11. Error handling and response design

`GlobalExceptionHandler` handles:

- Custom `ApiException` subclasses (`404`, conflict, business errors).
- DTO validation and constraint violations.
- Malformed JSON/type mismatches.
- Authentication errors.
- Database integrity and optimistic-locking conflicts.
- General database errors.
- Unexpected errors.

Generic/customer/auth/data endpoints commonly use `ApiResponse<T>` with request ID, message, and data. Errors use `ApiErrorResponse` with timestamp/request ID/status/code/message/path/validation errors. Some Bachat endpoints return DTO/Page directly, so response wrapping is not completely uniform.

The request ID helps connect a frontend error to backend logs. A safe client ID is preserved; unsafe input is replaced.

## 12. Configuration to remember

| Property | Current default |
| --- | --- |
| `server.port` | `8081` |
| JWT issuer | `daily-collection` |
| JWT TTL | 60 minutes |
| CORS origins | localhost/127.0.0.1 port 5173 |
| Database | MySQL `daily_collection` on localhost:3306 |
| JPA schema mode | `update` |
| Hibernate timezone | UTC |
| Open Session in View | false |

Environment variables can override JWT, CORS, bootstrap administrator, and database settings. In production use strong external secrets, a restricted database account, TLS, migration tooling such as Flyway/Liquibase, and `validate` rather than relying on `ddl-auto=update`.

## 13. Testing status and limitations

Tests cover JWT, request ID behavior, customer service behavior, and Bachat account/collection/calculation/closure/dashboard/profile services. The previously recorded test run executed 31 tests: 29 passed and two customer tests failed to compile/run correctly because their fixture used an older 8-field `CreateCustomerRequest` while production now has 10 fields (`photoUrl`, `notes`). Re-run the suite before claiming it is currently green.

Also remember:

- The current datasource properties are MySQL, even though H2 remains a dependency.
- There are no typed backend loan, EMI, notification, penalty, or FD modules.
- Generic data endpoints are flexible but a major authorization/security weakness.
- `ddl-auto=update` is convenient for development, not a controlled production migration strategy.

## 14. Interview-ready short explanation

> “This is a layered Spring Boot REST backend. Controllers expose JSON APIs and validate immutable record DTOs. Services implement business rules inside transactions, repositories use Spring Data JPA, and Hibernate maps the domain entities to MySQL. Security is stateless: login authenticates a BCrypt password and returns an HMAC-signed JWT. A once-per-request filter verifies the token and revocation hash, reloads the active user, and stores a principal with role authorities in Spring Security’s context. Method-level `@PreAuthorize` rules protect admin and collector actions. The main business domain is customer Bachat accounts, actual daily collections, derived savings/pending/penalty/interest/reward calculations, and a permanent closure snapshot. Central exception handling and request IDs provide consistent diagnostics. The biggest improvement needed is record-level collector ownership and stricter authorization for the generic data API.”

## 15. Likely interview questions

**Why DTO instead of accepting an entity?**  
DTOs prevent over-posting, hide persistence details, provide API-specific validation, and keep entity relationships out of JSON serialization.

**Why `@Transactional` on service methods?**  
Business operations can involve multiple reads/writes. A transaction makes them atomic and rolls back on failure.

**Why stateless JWT?**  
Each request contains its authentication proof, so the server does not maintain an HTTP session. This scales easily, but revocation/refresh and token storage require care.

**Difference between 401 and 403?**  
401 means missing/invalid authentication. 403 means identity is known but permission is insufficient.

**Why reload the user after parsing JWT?**  
The token proves the signed identity, while reloading checks current database status and authorities. A disabled/deleted user is denied immediately.

**Why store a token hash on logout?**  
It enables revocation without storing a usable bearer credential. A leaked revocation table does not directly reveal raw tokens.

**Why `EnumType.STRING`?**  
Database values remain readable and do not break when enum ordering changes, unlike ordinal storage.

**Why LAZY relationships?**  
Avoid loading entire object graphs unnecessarily. Services load only what a use case needs and convert it to response DTOs.

**Why soft delete customer?**  
Financial/history records keep their relationship and auditability. The user becomes inactive without destroying data.

**What would you improve first?**  
Remove raw-token logging, enforce collector ownership at service/query level, secure/replace `/api/data/**`, externalize secrets, add database unique constraints/migrations, expand audit/security tests, and add production operational controls.
