# MODUSERSKC-151 mod-settings migration Implementation Plan

**Goal:** Read password-reset and forgotten-username/password settings from mod-settings (scope `mod-users-bl`) first, falling back to mod-configuration (`USERSBL`) per missing key. Spec: `spec.md`.

**Conventions:** Commit per task using the repository's existing convention. Lombok, `@HttpExchange`, checkstyle, JUnit 5 + Mockito (`unit-testing` skill rules). Unit tests tag `unit`, ITs tag `integration`.

**Pinned decisions (reviewer notes):**
- Permission set names (mod-users-bl precedent, descriptor lines 391-399, action-verb suffix):
  - `mod-settings.global.read.mod-users-bl.config.manage`
  - `mod-settings.global.write.mod-users-bl.config.manage`
- Handlers use `mod-settings.entries.collection.get` plus the read permission above.
- `forgottenUsernameFields` / `forgottenPasswordFields` value: one string of user field paths separated by any non-`[\w.]` characters, e.g. `personal.email,personal.phone,username`. It is split with the same regex `[^\w.]+` as the mod-configuration value in `ForgottenUsernamePasswordService.getLocateUserFields` (line ~126). It replaces the whole alias list for that flow: when the entry exists, mod-configuration is not queried.
- Key verification: `resetPasswordHost`, `resetPasswordPath`, `forgotPasswordPath` confirmed in mod-users-bl `PasswordResetSetting.java`. The other five keys (`resetPasswordLinkExpirationTime`, `resetPasswordLinkExpirationUnitOfTime`, `putResetTokenInQueryParams`, `forgottenUsernameFields`, `forgottenPasswordFields`) have NO upstream precedent (grep of mod-settings, mod-users-bl, mod-configuration found none; mod-users-bl only has legacy codes `forgotten.username/password` in BLUsersAPI). They are new names defined here and must be confirmed with the team.

negative-constraints: honored. Task 2 and 3 keep ConfigurationClient/Service and the `configuration` requirement (non-goal); no migration tool; base-url call untouched (Task 1 only adds a method); no API contract or business-rule changes; scope fixed to `mod-users-bl`.

---

### Task 1: mod-settings entries client and service
**Files:** `integration/settings/SettingsClient.java`, `SettingsService.java`, new `integration/settings/model/SettingsEntries` (+ entry DTO, `items` with `key`, `value`), new `service/PasswordResetSetting.java` enum.
Test-first: yes — `SettingsServiceTest`: `getSettings(keys)` returns Map<key,value> for matching entries, skips null values, returns empty map on no items; query is `scope==mod-users-bl and (key==a or key==b)`.
- Add `GET settings/entries?query=&limit=` to `SettingsClient` (leave `base-url` method alone) and `SettingsService.getPasswordResetSettings(Collection<PasswordResetSetting>)`.
- Enum maps legacy code -> key per the spec table; constants for scope and the two new forgotten-fields keys.

### Task 2: PasswordResetService reads settings first
**Files:** `service/PasswordResetService.java` (`sendPasswordRestLink`, ~config lookup via `getAllModuleConfigsValidated`), `PasswordResetServiceTest`.
Test-first: yes — settings-only (ConfigurationService never called), fallback for one missing key, mixed, neither (defaults, expiration cap unchanged).
- Query settings for the six keys; call `ConfigurationService` only for codes missing from the result and only if any are missing; merge by legacy code; existing defaults/validation unchanged.

### Task 3: ForgottenUsernamePasswordService reads settings first
**Files:** `service/ForgottenUsernamePasswordService.java:119-128` (`getLocateUserFields`), `ForgottenUsernamePasswordServiceTest`.
Test-first: yes — settings entry present uses split fields and skips mod-configuration; absent falls back to alias query; both empty returns `DEFAULT_FIELDS_TO_LOCATE_USER`.
- Pick key by flow (`forgottenUsernameFields` for `FORGOTTEN_USERNAME_ALIASES`, `forgottenPasswordFields` for `FORGOTTEN_PASSWORD_ALIASES`); split with the existing regex.

### Task 4: Wiremock stubs and ITs
**Files:** new `src/test/resources/wiremock/stubs/settings/*.json` (entries responses `items`/`resultInfo`, plus empty), `it/GeneratePasswordResetLinkIT.java`, `it/ForgottenPasswordEmailLinkIT.java`.
Test-first: yes — IT with settings stub overriding expiration/path/forgotten fields; existing `stubs/config/*.json` ITs gain an empty `/settings/entries` stub and keep passing via fallback.

### Task 5: Module descriptor
**Files:** `descriptors/ModuleDescriptor-template.json` (`requires` ~line 211; three handlers ~100, 117, 130; permission sets).
Test-first: no — descriptor config.
- Add `settings 1.1` to `requires` (keep `configuration 2.0`); add `mod-settings.entries.collection.get` and the pinned read permission to the three handlers; define the pinned read and write permission sets (copy displayName/description style from mod-users-bl).

### Task 6: README and NEWS
**Files:** `README.md` (~195-227 section, TOC line 22), `NEWS.md` (v4.1.0 in progress).
Test-first: no — docs.
- Document both options (mod-settings preferred, mod-configuration fallback), key table incl. the field-list value format, example POSTs to `/settings/entries` with scope `mod-users-bl`, required permissions; add `* ... (MODUSERSKC-151)`.
