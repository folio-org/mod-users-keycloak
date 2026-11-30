# MODUSERSKC-151 Tenant-Init Migration Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans. Steps use checkbox syntax.

**Goal:** Remove runtime mod-configuration reads; copy eligible USERSBL entries into mod-settings during tenant enable/upgrade.

**Architecture:** New `ConfigurationToSettingsMigrationService` called last in `UsersTenantService.afterTenantUpdate`, wrapped so failures only log. Reads via the retained `ConfigurationClient`, GET-then-POST against mod-settings. Runtime services read mod-settings only.

**Tech Stack:** Java 21, Spring Boot, `@HttpExchange` clients, JUnit 5, Mockito, WireMock.

**Spec:** `docs/superpowers/tasks/2026-11-30-moduserskc-151-tenant-init-migration/spec.md`

Commit per task using the repository's existing convention (branch MODUSERSKC-151 ticket prefix).

## Global Constraints

- Scope `mod-users-bl`; settings keys and `.config.manage` permission names unchanged.
- Never overwrite existing mod-settings keys; no done-marker; migration failure never fails `_tenant`.
- Keep `OkapiConfigurationProperties` untouched.

## Review Focus

- All forgotten-field aliases present, only some enabled: merged value contains only enabled ones.
- mod-settings key already exists for only one of the two forgotten keys: only the missing one is posted.
- Blank/whitespace value entries: treated as not migratable (null check plus blank).
- mod-configuration returns empty list: no POSTs, no warning.
- mod-settings POST 403 mid-way: warning logged, remaining entries not attempted, tenant call succeeds.

---

### Task 1: Remove the runtime fallback

**Files:**
- Modify: `src/main/java/org/folio/uk/service/PasswordResetService.java:59,126-138` (drop `configurationService` field, `missingCodes` legacy branch; keep `MODULE_NAME` only if still used)
- Modify: `src/main/java/org/folio/uk/service/ForgottenUsernamePasswordService.java:53,123-139` (drop `configurationService` and `configsMap` fallback; keep `FORGOTTEN_*_ALIASES` and `MODULE_NAME_CONFIG`, now used by migration)
- Test: `PasswordResetServiceTest`, `ForgottenUsernamePasswordServiceTest`, `PasswordResetControllerTest` (remove `ConfigurationService` mocks/legacy cases); ITs `GeneratePasswordResetLinkIT`, `ForgottenPasswordEmailLinkIT`, `ForgottenUsernamePasswordIT` (drop config stubs, rely on settings stubs)

**Interfaces:** Produces: services depending only on `SettingsService`. `ConfigurationService` stays until Task 3 uses it.

- [ ] **Step 1:** Update the unit tests/ITs above to assert settings-only behaviour, including a case where settings are empty and no mod-configuration call is made (WireMock verify zero requests to `/configurations/entries`).
- [ ] **Step 2:** Run `mvn test -Dtest=PasswordResetServiceTest,ForgottenUsernamePasswordServiceTest` ; expect failures on removed legacy expectations.
- [ ] **Step 3:** Remove the fallback code as listed; settings absence falls back to existing defaults/errors as before.
- [ ] **Step 4:** Run the same tests plus the three ITs via `mvn failsafe:integration-test -Dit.test=**/GeneratePasswordResetLinkIT.java` (repeat per IT); expect PASS.

Test-first: yes — settings-empty case makes no mod-configuration request and uses defaults/error as before.

### Task 2: Settings write path

**Files:**
- Create: `src/main/java/org/folio/uk/integration/settings/model/SettingsEntryRequest.java` — `record SettingsEntryRequest(UUID id, String scope, String key, String value)`
- Modify: `integration/settings/SettingsClient.java` — add `@PostExchange("settings/entries") void createEntry(@RequestBody SettingsEntryRequest)`
- Modify: `integration/settings/SettingsService.java` — add `Set<String> getExistingKeys(Collection<String> keys)` (reuses the existing scope/key query) and `void createEntry(String key, String value)` (random UUID, scope `mod-users-bl`)
- Test: `SettingsServiceTest`

**Interfaces:** Produces: `SettingsService.getExistingKeys(Collection<String>)`, `SettingsService.createEntry(String, String)`.

- [ ] **Step 1:** Add tests: `createEntry_postsBodyWithScopeKeyValueAndUuid` (ArgumentCaptor on client) and `getExistingKeys_returnsOnlyKeysPresent`.
- [ ] **Step 2:** Run `mvn test -Dtest=SettingsServiceTest`; expect FAIL.
- [ ] **Step 3:** Implement as signatures above.
- [ ] **Step 4:** Run again; expect PASS.

Test-first: yes — createEntry posts body with scope `mod-users-bl`, given key/value and non-null UUID.

### Task 3: Migration service and tenant hook

**Files:**
- Create: `src/main/java/org/folio/uk/service/ConfigurationToSettingsMigrationService.java` — `void migrate()`
- Modify: `integration/configuration/ConfigurationService.java` — add `List<Config> getEntries(String module)` if no existing method fits (reuse `getAllModuleConfigs` otherwise, check `Config` exposes `enabled`)
- Modify: `service/UsersTenantService.java` (`afterTenantUpdate`) — call `migrationService.migrate()` after `markCurrentVersion()`
- Test: `ConfigurationToSettingsMigrationServiceTest`, `UsersTenantServiceTest` (new)

**Interfaces:** Consumes: Task 2 `SettingsService` methods; `PasswordResetSetting.getLegacyCode()/key`, `FORGOTTEN_USERNAME_ALIASES`, `FORGOTTEN_PASSWORD_ALIASES`. Produces: `migrate()` never throws.

- [ ] **Step 1:** Write unit tests (strict Mockito): `migrate_createsMappedKeysForEnabledEntries`; `migrate_mergesForgottenAliasesCommaSeparated`; `migrate_skipsDisabledNullBlankAndUnknownCodes`; `migrate_skipsKeysAlreadyInSettings`; `migrate_rerunCreatesNothing`; `migrate_configurationFailure_logsAndDoesNotThrow`; `migrate_settingsPostForbidden_logsAndDoesNotThrow`. In `UsersTenantServiceTest`: `afterTenantUpdate_migrationRuns_afterExistingSteps` (InOrder) .
- [ ] **Step 2:** Run `mvn test -Dtest=ConfigurationToSettingsMigrationServiceTest,UsersTenantServiceTest`; expect FAIL.
- [ ] **Step 3:** Implement: fetch `module==USERSBL`; filter enabled, non-blank value, code in legacy codes or aliases; build key-to-value map (aliases joined with `,` in alias-list order); drop keys from `getExistingKeys`; POST the rest; catch `RuntimeException` around everything, `log.warn` with tenant id (from `FolioExecutionContext`) and exception message.
- [ ] **Step 4:** Run tests again; expect PASS.

Test-first: yes — enabled entries are posted to settings with mapped keys; existing keys are never posted.

### Task 4: Descriptor and cleanup of unused config wiring

**Files:**
- Modify: `descriptors/ModuleDescriptor-template.json` — remove `configuration.entries.collection.get` from forgotten password/username and password-reset link handlers (~l.100,119,134); add to the `_tenant` handler (l.~191) modulePermissions: `configuration.entries.collection.get`, `mod-settings.entries.item.post`, `mod-settings.entries.collection.get`, `mod-settings.global.write.mod-users-bl.config.manage`; mark `configuration` in `optional` instead of `requires` (l.~217)
- Delete: `src/test/.../integration/configuration/ConfigurationServiceTest.java` only if Task 3 left `ConfigurationService` unchanged in behaviour; otherwise keep and adjust
- Modify: `configuration/HttpClientConfiguration.java` — keep `configurationClient` bean (the migration uses it)
- Test: `ModuleDescriptorTest`-style check if one exists; otherwise covered by Task 5 IT

**Interfaces:** none.

- [ ] **Step 1:** Edit descriptor as listed; validate JSON by `mvn clean install -DskipTests` (checkstyle and descriptor processing).
- [ ] **Step 2:** Grep `configuration.entries.collection.get` in the descriptor; expect only the `_tenant` handler (and permissionSets definition if present).

Test-first: no — descriptor JSON change, verified by AC1 grep and the Task 5 IT.

### Task 5: Migration IT (AC7) and fixtures

**Files:**
- Modify: `src/test/resources/wiremock/stubs/config/*.json` — repurpose as migration source (enabled, disabled, null-value, unknown-code, alias entries); add `stubs/settings/post-entries.json` (204)
- Create: `src/test/java/org/folio/uk/integration/TenantInitMigrationIT.java` extending `BaseIntegrationTest`

**Interfaces:** Consumes: Tasks 1-4.

- [ ] **Step 1:** Write the IT: call `_tenant` enable/upgrade; verify WireMock received `GET /configurations/entries`, `GET /settings/entries`, and `POST /settings/entries` bodies for expected keys only. Assert each outbound request carries headers `X-Okapi-Token` (non-blank) and `tenant` header matching the test tenant (the `X-Okapi-Tenant` name as sent by the client; assert both if both are present). Assert the descriptor `_tenant` handler modulePermissions contain the four permissions listed in Task 4 (parse `descriptors/ModuleDescriptor-template.json`). Add a second case with WireMock returning 403 on POST: `_tenant` still returns success.
- [ ] **Step 2:** Run `mvn failsafe:integration-test -Dit.test=**/TenantInitMigrationIT.java`; fix wiring until PASS.
- [ ] **Step 3:** Run `mvn verify` once for full regression.

Test-first: yes — upgrade with WireMock-stubbed sources posts only eligible entries with `X-Okapi-Token` and `tenant` headers present, and survives POST 403.

### Task 6: Docs

**Files:**
- Modify: `README.md:195-265` (describe tenant-init migration, idempotency, never overwrites, retried on each upgrade, failures only warn; drop fallback text and mod-configuration POST example)
- Modify: `NEWS.md:3` (replace "mod-configuration fallback" wording with migration to mod-settings on tenant init, MODUSERSKC-151)

- [ ] **Step 1:** Edit both; grep README/NEWS for "fallback"; expect none.

Test-first: no — documentation only.

## Negative-constraint pass

- No runtime mod-configuration read / no new fallback: Task 1 (zero-request assertion), Task 4 descriptor.
- No overwriting, no done-marker: Task 3 skip-existing test; no state storage task exists.
- No key/scope/permission renames: Global Constraints, Tasks 2-4 reuse existing names.
- No non-USERSBL or per-user migration: Task 3 queries `module==USERSBL`, scope-global POST only.
- No change to `OkapiConfigurationProperties`/Kafka listener: untouched.
- Failure must not fail tenant enable: Task 3 and Task 5 403 case.
