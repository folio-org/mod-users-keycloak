# Technical Research

**Task**: tenant init mod-configuration mod-settings data migration
**Generated**: 2026-11-30
**Research path**: filesystem

---

## 1. Original Context

MODUSERSKC-151 rework in mod-users-keycloak (branch MODUSERSKC-151 already has settings-first-with-mod-configuration-fallback commits; prior run artifacts in docs/superpowers/tasks/2026-11-30-moduserskc-151-migrate-settings/). New requirement from the user: do NOT read from mod-configuration at all (remove the fallback; settings only from mod-settings, scope mod-users-bl). Instead, during tenant initialization (module _/tenant enable/upgrade hook), migrate existing USERSBL entries from mod-configuration into mod-settings. Research: how tenant init/hooks work in this repo (Eureka: tenant parameters, TenantController/entitlement lifecycle, any existing init hooks), how other FOLIO modules (e.g. mod-users-bl, mod-tlr) migrated configuration data on tenant init, mod-settings API for writing entries (POST /settings/entries, scope permissions, idempotency/conflict behaviour, tenant header), mod-configuration read API, and which code/stubs/descriptor/README parts from the fallback implementation must be removed or changed. Reference dirs: /Users/ppullolickal/sourcecode/folio-other/mod-settings, /Users/ppullolickal/sourcecode/folio-other/mod-configuration.

---

## 2. Codebase Findings

### Existing Implementations
- `src/main/java/org/folio/uk/controller/UsersKeycloakTenantController.java` — extends folio-spring-base `TenantController`, delegates to `UsersTenantService`. No custom logic.
- `src/main/java/org/folio/uk/service/UsersTenantService.java` — extends `TenantService`; overrides `afterTenantUpdate(TenantAttributes)` (runs on every enable/upgrade): `tokenService.renewToken()`, `systemUserService.create()`, `realmService.setupRealm()`, `kafkaAdminService.restartEventListeners()`, `tenantModuleVersionService.markCurrentVersion()`. Also `beforeTenantDeletion` / `afterTenantDeletion`. This is the only existing init hook; the natural place for a migration step. Liquibase runs in the super class (no DB-level data to migrate here; module is not the owner of the config data).
- `src/main/java/org/folio/uk/integration/settings/SettingsClient.java` — `@HttpExchange`; only `GET base-url` and `GET settings/entries?query&limit`. No POST.
- `.../settings/SettingsService.java` — `getBaseUrl()`, `getSettings(keys)` (query `scope==mod-users-bl and (key==a or key==b)`; skips null values).
- `.../settings/model/SettingsEntry.java` — record `(key, value)` only; no `id`/`scope`/`userId` (needed for a POST body; mod-settings requires `id`, `scope`, `key`, `value`).
- `.../settings/model/SettingsEntries.java`, `BaseUrlResponse.java`.
- `src/main/java/org/folio/uk/service/PasswordResetSetting.java` — enum mapping legacy code to settings key; `SCOPE = "mod-users-bl"`, `FORGOTTEN_USERNAME_FIELDS_KEY`, `FORGOTTEN_PASSWORD_FIELDS_KEY`. Mapping: FOLIO_HOST->resetPasswordHost, RESET_PASSWORD_UI_PATH->resetPasswordPath, FORGOT_PASSWORD_UI_PATH->forgotPasswordPath, RESET_PASSWORD_LINK_EXPIRATION_TIME->resetPasswordLinkExpirationTime, ..._UNIT_OF_TIME->resetPasswordLinkExpirationUnitOfTime, PUT_RESET_TOKEN_IN_QUERY_PARAMS->putResetTokenInQueryParams. Reusable as the migration mapping.
- Fallback code to remove/alter:
  - `integration/configuration/ConfigurationClient.java` (GET `configurations/entries?query=module==X`), `ConfigurationService.java`, `model/Config.java`, `model/Configurations.java`. Note `integration/configuration/OkapiConfigurationProperties.java` is NOT mod-configuration related (used by `KafkaMessageListener`) — keep.
  - `configuration/HttpClientConfiguration.java` — `configurationClient` bean (lines ~27-30) and import.
  - `service/PasswordResetService.java` — field `configurationService` (l.59), legacy branch in `getPasswordResetConfigs()` (l.~133-138; `missingCodes` logic), `MODULE_NAME` still used in error message.
  - `service/ForgottenUsernamePasswordService.java` — field `configurationService` (l.53), `configsMap` fallback in `getLocateUserFields` (l.~131-139), `MODULE_NAME_CONFIG`, alias lists (`FORGOTTEN_*_ALIASES`) possibly only used for fallback.
  - `PasswordResetSetting.legacyCode` stays useful for the migration and for the config-map keys used downstream.

### Architecture and Layers Affected
Tenant lifecycle (controller/`TenantService`), integration clients (settings, configuration), service layer (PasswordResetService, ForgottenUsernamePasswordService), module descriptor, tests/stubs, docs.

### Integration Points
- mod-configuration `GET /configurations/entries?query=module==USERSBL` (ramls in `/Users/ppullolickal/sourcecode/folio-other/mod-configuration/ramls/configuration`; descriptor path `/configurations/entries`; permission `configuration.entries.collection.get`). Entry fields: `id, module, configName, code, description, default, enabled, value`.
- mod-settings `POST /settings/entries` (operationId postSetting): body requires `id` (uuid), `scope`, `key`, `value` (optional `userId`). Returns 204. Write needs `mod-settings.global.write.<scope>` in X-Okapi-Permissions; descriptor permission `mod-settings.entries.item.post`. Tenant via `X-Okapi-Tenant` (folio-spring-base client adds from `FolioExecutionContext`).
- **Conflict behaviour (important)**: `SettingsStorage.createEntry` does `INSERT ... ON CONFLICT (scope,key[,userId]) DO NOTHING`; when `rowCount == 0` it throws `ForbiddenException` (HTTP 403). So re-posting an existing scope/key yields 403, not 409, and does not overwrite. Unique indexes `settings_scope_key_global` / `settings_scope_key_users`. Idempotency therefore requires a prior GET (`scope==mod-users-bl and key==...`) or treating 403 as "exists / not permitted" (ambiguous).
- Existing descriptor modulePermissions already carry `mod-settings.global.read.mod-users-bl.config.manage` and `mod-settings.entries.collection.get` and the write permission is defined in permissionSets (`mod-settings.global.write.mod-users-bl.config.manage`, ~l.286), but is not in any `_tenant` modulePermissions.

### Patterns and Conventions
Spring `@HttpExchange` clients registered as beans in `HttpClientConfiguration`; Lombok `@RequiredArgsConstructor`; records for DTOs; Log4j2.

---

## 3. Documentation Findings

### Guides and Architecture Docs
No `.ai-run/guides/` consulted; repo has `AGENTS.md`, README section "mod-settings and mod-configuration properties" (l.195-265) describing fallback and the mod-configuration table/POST example; `NEWS.md` l.3 "...with mod-configuration fallback (MODUSERSKC-151)".
Prior run artifacts: `docs/superpowers/tasks/2026-11-30-moduserskc-151-migrate-settings/{spec.md,plan.md,technical-analysis.md}`.

### Architectural Decisions
mod-settings README: scope permissions must carry an action verb for Eureka (hence `.config.manage`). Settings scope is `mod-users-bl` (matches the consumer-side ui permission naming).

### Derived Conventions
Tenant hook = override `afterTenantUpdate`. In mod-users-bl, only the `SettingsClient`/`PasswordResetLinkServiceImpl` read side was found; mod-users-bl and mod-tlr (settings kept in own DB via Liquibase, `TlrSettingsRepository`) have no mod-configuration-to-settings migration on tenant init to copy. No precedent found in the sampled repos.

---

## 4. Testing Landscape

### Existing Coverage
- `src/test/java/.../integration/configuration/ConfigurationServiceTest.java` (delete with the service).
- `integration/settings/SettingsServiceTest.java`, `service/PasswordResetServiceTest.java`, `ForgottenUsernamePasswordServiceTest.java`, `controller/PasswordResetControllerTest.java` (mock `ConfigurationService`; need cleanup).
- ITs: `GeneratePasswordResetLinkIT`, `ForgottenPasswordEmailLinkIT`, `ForgottenUsernamePasswordIT`, `KafkaEventConfirmationIT`, base `BaseIntegrationTest` (WireMock; Testcontainers).
- WireMock stubs: `src/test/resources/wiremock/stubs/config/*.json` (11 files, mod-configuration; delete or repurpose as migration-source fixtures) and `stubs/settings/{get-base-url,get-entries-empty,get-entries-forgotten-fields,get-entries-reset-overrides}.json`.
- `UsersTenantService` has no dedicated test found.
Framework: JUnit 5, Mockito, WireMock, Testcontainers; `mvn test` (unit tag), `mvn verify` / failsafe for ITs.

### Coverage Gaps
No tests for tenant-init hook behaviour, settings POST, or migration.

---

## 5. Configuration and Environment

### Environment Variables
None specific to this feature found; `application.yml` has defaults `reset-password.ui-path.default` / `forgot-password.ui-path.default` (README mentions them).

### Configuration Files
`descriptors/ModuleDescriptor-template.json`: `requires` has `configuration 2.0` (l.~217) and `settings 1.1`; `configuration.entries.collection.get` appears in modulePermissions at l.100, 119, 134 (forgotten password/username, password-reset link). `_tenant` interface v2.0 (l.191) has no modulePermissions. `DeployConfig.json` present.

### Feature Flags and Deployment Concerns
Eureka: `_tenant` is invoked by mgr-tenant-entitlements on enable/upgrade; tenant-init calls to other modules go through the module's own sidecar/system-user context. Whether `afterTenantUpdate` has a usable token/permission context for outbound calls to mod-configuration/mod-settings was not verified (existing hook already calls Keycloak/users via `tokenService.renewToken()` and system user).

---

## 6. Risk Indicators

- mod-settings returns 403 (not 409) on duplicate scope/key and `DO NOTHING`; naive POST is not idempotent, and 403 conflates permission failure and conflict.
- Speculative: the `_tenant` call carries limited permissions (modulePermissions on `_tenant` handler empty); calls to `configuration.entries.collection.get`, `mod-settings.entries.item.post`, `mod-settings.global.write.mod-users-bl.config.manage` may need adding to `_tenant` handler modulePermissions and `requires` ordering (mod-settings/mod-configuration may not be enabled yet, or not at all, on a tenant); migration failure must probably not fail tenant enable.
- Speculative: `SettingsEntry` record needs `id`/`scope` for POST; a separate write model may be cleaner.
- Speculative: removing `configuration` from `requires` is a breaking-ish descriptor change if the tenant-init read still needs it (it does, for migration), so the requirement likely stays as optional/required.
- Speculative: entries for forgotten username/password fields live under multiple legacy codes (userName/phoneNumber/email aliases) and must be merged into `forgottenUsernameFields`/`forgottenPasswordFields`; need the alias lists (currently in ForgottenUsernamePasswordService) retained for migration.
- Disabled legacy entries (`enabled=false`) and null values: fallback code filtered on null code/value only.
- Wide test cleanup surface (4 unit tests + 11 stubs + ITs) when removing fallback.
- No existing precedent in mod-users-bl / mod-tlr for this migration.

---

## 7. Summary for Complexity Assessment

Layers: tenant lifecycle hook (`UsersTenantService.afterTenantUpdate`), HTTP integration clients (new POST on `SettingsClient`; mod-configuration client retained only for the one-shot migration read), service layer (removal of fallback in `PasswordResetService` and `ForgottenUsernamePasswordService`), module descriptor (modulePermissions on `_tenant`, remove `configuration.entries.collection.get` from runtime handlers), README/NEWS and tests. Roughly 8-12 main files and 10-20 test/stub files affected.

Novelty is moderate: the hook exists and the clients are simple, but no in-ecosystem precedent was found for configuration-to-settings migration, and mod-settings returns 403 on duplicates so idempotency must be designed (GET-then-POST). Permissions for the tenant-init context are the main unknown.

Test posture: reading paths are well covered with mocks/WireMock; tenant hook and the write path have no tests. Key risks: idempotency, permissions/ordering during entitlement, and failure semantics of the migration.

---

## 8. External References

None named by the task (reference dirs mod-settings and mod-configuration were read as listed above: `/Users/ppullolickal/sourcecode/folio-other/mod-settings/src/main/resources/openapi/*.yaml`, `.../storage/SettingsStorage.java`, `/Users/ppullolickal/sourcecode/folio-other/mod-configuration/descriptors/ModuleDescriptor-template.json`).
