# MODUSERSKC-151 rework: migrate mod-configuration USERSBL data to mod-settings on tenant init

## Goal
Password-reset and forgotten-username/password flows read settings only from mod-settings (scope `mod-users-keycloak`, existing key names, permission names `.config.manage` unchanged). Existing USERSBL entries in mod-configuration are copied into mod-settings during tenant initialization instead of being read at runtime.

## Behavior
1. Runtime: remove every mod-configuration read (fallback) from `PasswordResetService` (`getPasswordResetConfigs`) and `ForgottenUsernamePasswordService` (`getLocateUserFields`). Remove the `configurationService` fields, legacy branches and the `configurationClient` bean wiring in `HttpClientConfiguration`. Keep `OkapiConfigurationProperties` (unrelated).
2. Migration hook: `UsersTenantService.afterTenantUpdate` (every enable/upgrade) calls a new migration service after the existing steps.
3. Source: a read-only mod-configuration client (`GET /configurations/entries?query=module==USERSBL`), used only by the migration.
4. Selection: only entries that are enabled, have a non-null value, and whose code maps to a `PasswordResetSetting` legacy code or a forgotten-fields alias.
5. Mapping: `PasswordResetSetting` legacy code to settings key. Forgotten-username/password alias codes are merged into one comma-separated value for `forgottenUsernameFields` / `forgottenPasswordFields`, using the same alias-to-key logic as the removed fallback (retain the alias lists for this).
6. Idempotency: GET existing mod-settings entries for scope `mod-users-keycloak` first; POST (`/settings/entries`, body `id` uuid, `scope`, `key`, `value`) only keys not present. Never overwrite. (mod-settings answers 403 on duplicates, so POST-and-ignore is not used.) Needs a new write model, since `SettingsEntry` has only key/value.
7. Failure semantics: any failure (mod-configuration or mod-settings absent/unreachable, 403, 5xx) logs a warning with tenant and reason and never fails tenant enable/upgrade. It is retried on the next upgrade; no done-marker.
8. Descriptor: remove `configuration.entries.collection.get` from the runtime handlers (forgotten password/username, password-reset link). Add to the `_tenant` handler modulePermissions: `configuration.entries.collection.get`, `mod-settings.entries.item.post`, `mod-settings.entries.collection.get`, `mod-settings.global.write.mod-users-keycloak.config.manage`. Keep `configuration` in `requires` as an optional interface.
9. Docs/tests: update README section (l.195-265) and NEWS.md (l.3) to describe migration instead of fallback. Keep and extend `ConfigurationServiceTest` (`getEntries` is still used by the migration) and clean the mocks in the other unit tests. Repurpose `stubs/config/*.json` as migration-source fixtures.

## Acceptance criteria
- AC1: No code path in the reset or forgotten flows calls mod-configuration; descriptor runtime handlers no longer list `configuration.entries.collection.get`.
- AC2: On tenant enable/upgrade, eligible enabled USERSBL entries are created in mod-settings under scope `mod-users-keycloak` with the mapped keys.
- AC3: Forgotten-fields aliases are merged into one comma-separated value per key.
- AC4: Existing mod-settings keys are never overwritten; re-running the hook creates nothing new.
- AC5: Disabled, null-value and unknown-code entries are not migrated.
- AC6: Failure of either system is logged as a warning (tenant and reason) and tenant enable/upgrade still succeeds.
- AC7: An IT verifies the `_tenant` permission context allows the outbound mod-configuration GET and mod-settings GET/POST calls (the required permissions and the headers sent).
- AC8: Unit tests cover the migration service (selection, mapping, merge, skip-existing, failure); the README and NEWS are updated.

## Non-goals
- No runtime read of mod-configuration, and no new fallback.
- No change to settings keys, scope or permission names.
- No overwriting or syncing of existing mod-settings values; no deletion of mod-configuration data.
- No done-marker or migration-state storage.
- No migration of non-USERSBL modules or per-user settings.
- No change to the `OkapiConfigurationProperties` / Kafka listener.
