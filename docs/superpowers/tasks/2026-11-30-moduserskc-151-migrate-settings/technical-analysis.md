# Technical Research

**Task**: mod-configuration mod-settings migration config settings (MODUSERSKC-151)
**Generated**: 2026-11-30
**Research path**: filesystem

---

## 1. Original Context

Implement MODUSERSKC-151. We need to migrate the settings from mod-configuration to mod-settings in mod-users-keycloak. See how other configurations are migrated in the existing commits (git history of mod-users-keycloak and other FOLIO modules). Reference source dirs: /Users/ppullolickal/sourcecode/folio-other/mod-settings, /Users/ppullolickal/sourcecode/folio-other/mod-configuration, /Users/ppullolickal/sourcecode/be/mod-users-keycloak (target repo).

---

## 2. Codebase Findings

### Existing Implementations
Java 21 / Spring Boot Maven module, package `org.folio.uk`.
- `integration/configuration/ConfigurationClient.java` - `@HttpExchange("configurations")`, `GET entries?query=&limit=`; helpers `lookupConfigByModuleName`, `lookupConfigByModuleNameAndQuery` (builds `module==X AND ...`).
- `integration/configuration/ConfigurationService.java` - `queryModuleConfigsByCodes(module, codes)` (CQL `code=="X" or ...`) and `getAllModuleConfigsValidated(module, expectedCodes)`; both return `Map<code,value>` (filters null code/value, last wins).
- `integration/configuration/model/{Config,Configurations}.java` - DTOs (generated style, `configs`, `enabled`, `code`, `value`).
- `service/PasswordResetService.java` - module `"USERSBL"`; reads codes `RESET_PASSWORD_UI_PATH`, `RESET_PASSWORD_LINK_EXPIRATION_TIME`, `RESET_PASSWORD_LINK_EXPIRATION_UNIT_OF_TIME`, `PUT_RESET_TOKEN_IN_QUERY_PARAMS`, `FOLIO_HOST`, `FORGOT_PASSWORD_UI_PATH` via `configurationService.getAllModuleConfigsValidated(MODULE_NAME, emptySet)` in `sendPasswordRestLink`. Defaults: `@Value reset-password.ui-path.default` (/reset-password), `forgot-password.ui-path.default` (/forgot-password), expiration 24 hours, host `http://localhost:3000`. Max expiration cap logic in `getExpirationTime`.
- `service/ForgottenUsernamePasswordService.java` - `MODULE_NAME_CONFIG="USERSBL"`; `getLocateUserFields` calls `configurationService.queryModuleConfigsByCodes(..., fieldAliases)` with aliases `userName`, `phoneNumber`, `email` (config codes `forgotten.username`/`forgotten.password` style stubs exist in tests); empty map -> `DEFAULT_FIELDS_TO_LOCATE_USER`; values split on `[^\w.]+`.
- `integration/settings/SettingsClient.java` + `SettingsService.java` - ALREADY exist but only for `base-url` interface (`GET base-url`, `BaseUrlResponse`), used for the link base URL. This is not mod-settings' `/settings/entries`.
- `configuration/HttpClientConfiguration.java` - registers `configurationClient` and `settingsClient` beans via `HttpServiceProxyFactory.createClient`.

### Architecture and Layers Affected
Integration clients (`integration/configuration`, `integration/settings`), service layer (PasswordResetService, ForgottenUsernamePasswordService), HTTP client bean config, module descriptor, README, NEWS.

### Integration Points
- `descriptors/ModuleDescriptor-template.json`: `requires` has `configuration 2.0` (line ~211) and `base-url 1.0`; modulePermissions use `configuration.entries.collection.get` on three handlers (~lines 100, 117, 130: password-reset-related/forgotten-password/password-reset link) plus `base-url.item.get`.
- mod-settings (`/Users/ppullolickal/sourcecode/folio-other/mod-settings`): interface `settings` version 1.2 in its descriptor (mod-users-bl precedent requires `settings 1.1`). `GET /settings/entries?query=scope==X and key==Y` returns `items`; entries have `scope`, `key`, `value`. Permissions: `mod-settings.entries.collection.get`, `mod-settings.global.read.<scope>`, `mod-settings.global.write.<scope>`. README of mod-settings (lines 63-67): for Eureka, scope permissions should end with an action verb (e.g. `.manage`), and use `replaces` when renaming.

### Patterns and Conventions
Declarative `@HttpExchange` clients + `@Service` wrappers + `@RequiredArgsConstructor`; Lombok; checkstyle (folio-java-checkstyle); wiremock stubs under `src/test/resources/wiremock/stubs/`.

---

## 3. Documentation Findings

### Guides and Architecture Docs
No `.ai-run/guides/` found. Repo has `AGENTS.md`, README section "mod-configuration properties" (README lines ~195-227, table of codes/defaults, also TOC line 22).

### Architectural Decisions
Precedent migration: mod-users-bl commit `555fdef` (MODUSERSBL-228, "Migrate to mod-settings for the configurations") and follow-up `8f66204` (MODUSERBL-234, FOLIO_HOST). Pattern: mod-settings preferred, mod-configuration kept as documented fallback (not removed); new `PasswordResetSetting` enum mapping legacy code -> setting key (`FOLIO_HOST`->`resetPasswordHost`, `RESET_PASSWORD_UI_PATH`->`resetPasswordPath`, `FORGOT_PASSWORD_UI_PATH`->`forgotPasswordPath`), scope `mod-users-bl`; query `scope==mod-users-bl and (key==a or key==b)`; descriptor adds `settings` to `requires`, module permissions `mod-settings.entries.collection.get` + `mod-settings.global.read.mod-users-bl`, and permission-set definitions for `mod-settings.global.read/write.mod-users-bl`; README documents both options with example POSTs. Also mod-tlr MODTLR-272 (migrate config values), MODTLR-97/104 (permission renaming, system user perms).

### Derived Conventions
NEWS.md "Version v4.1.0 (in progress)" bullet list with ticket id, e.g. `* ... (MODUSERSKC-NNN)`.

---

## 4. Testing Landscape

### Existing Coverage
- `src/test/java/org/folio/uk/integration/configuration/ConfigurationServiceTest.java`
- `service/PasswordResetServiceTest.java` (mocks `SettingsService`, `ConfigurationService`), `service/ForgottenUsernamePasswordServiceTest.java`, `controller/PasswordResetControllerTest.java` (`@MockitoBean`)
- ITs: `it/GeneratePasswordResetLinkIT.java`, `it/ForgottenPasswordEmailLinkIT.java` using `@WireMockStub` with `/wiremock/stubs/config/*.json` (11 stubs: expiration days/minutes/weeks, invalid exp/unit, empty response, forgottenData, custom forgot-password) and `/wiremock/stubs/settings/get-base-url.json`.

### Testing Framework and Patterns
JUnit 5, Mockito, Testcontainers, WireMock stubs via `@WireMockStub`; unit tag `unit`, IT tag `integration` (failsafe).

### Coverage Gaps
No tests exist for a `/settings/entries` client (no stubs under wiremock/stubs/settings for entries).

---

## 5. Configuration and Environment

### Environment Variables
Not directly related; `okapi.url` via `OkapiConfigurationProperties`.

### Configuration Files
`src/main/resources/application.yml` (no mod-configuration entries; `reset-password.ui-path.default` and `forgot-password.ui-path.default` resolved with `@Value` defaults). `BaseIntegrationTest.java` wires wiremock.

### Feature Flags and Deployment Concerns
None found.

---

## 6. Risk Indicators

- Speculative: tenants with existing mod-configuration `USERSBL` data need a fallback or migration path; mod-users-bl kept both. Choosing replace vs. fallback is a spec decision.
- Settings model differs: mod-configuration has expiration time/unit, query-params flag and forgotten-data alias codes (more than the 3 keys migrated in mod-users-bl); key naming for those has no precedent in mod-users-bl and must be defined.
- Name clash risk: existing `integration/settings/SettingsClient`/`SettingsService` serve `base-url`; new entries client needs distinct naming or extension.
- Descriptor: `configuration` interface is required (not optional); changing requires/permissions affects Eureka capability generation; mod-settings Eureka permission naming gotcha (action verb suffix).
- Changing multiple integration tests/stubs (11 config stubs) to mod-settings response shape (`items`, `resultInfo`).
- ConfigurationService throws `UnprocessableEntityException` NOT_FOUND on missing codes (currently empty required set so inert).

---

## 7. Summary for Complexity Assessment

Layers touched: HTTP client/integration (new mod-settings entries client, possibly retire ConfigurationClient/Service), service layer (PasswordResetService, ForgottenUsernamePasswordService), bean config, module descriptor (requires + modulePermissions in 3 handlers + permission set definitions), README/NEWS. Roughly 8-12 main files and 6-10 test/stub files.

Technical novelty is low: a close precedent exists in mod-users-bl (MODUSERSBL-228/234) and an existing Spring `@HttpExchange` client pattern in this repo. Main design choices are key naming for the non-URL settings and fallback vs. hard cutover.

Test posture is good: unit tests and wiremock-based ITs cover both consuming services; stubs must be added/reshaped for `/settings/entries`. Key risks are backward compatibility for existing tenants and Eureka permission naming.

---

## 8. External References

None named by the task (reference dirs were repo sources, read: mod-settings README/descriptor and mod-users-bl commit 555fdef).
