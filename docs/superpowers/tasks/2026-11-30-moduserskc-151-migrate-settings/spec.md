# MODUSERSKC-151: Migrate settings from mod-configuration to mod-settings

## Goal
Read password-reset and forgotten-username/password settings from mod-settings first, falling back to mod-configuration (module `USERSBL`) when mod-settings has no value. This follows mod-users-bl 555fdef (MODUSERSBL-228) and 8f66204 (MODUSERBL-234).

## Design
- Scope is `mod-users-bl`, so entries already set for mod-users-bl are shared.
- A `PasswordResetSetting` enum maps each legacy mod-configuration code to a mod-settings key:

| Legacy code | Key |
|---|---|
| FOLIO_HOST | resetPasswordHost |
| RESET_PASSWORD_UI_PATH | resetPasswordPath |
| FORGOT_PASSWORD_UI_PATH | forgotPasswordPath |
| RESET_PASSWORD_LINK_EXPIRATION_TIME | resetPasswordLinkExpirationTime |
| RESET_PASSWORD_LINK_EXPIRATION_UNIT_OF_TIME | resetPasswordLinkExpirationUnitOfTime |
| PUT_RESET_TOKEN_IN_QUERY_PARAMS | putResetTokenInQueryParams |
| forgotten-data aliases (userName, phoneNumber, email) | forgottenUsernameFields, forgottenPasswordFields (new, no precedent) |

  The first three keys are confirmed against mod-users-bl `PasswordResetSetting`.
- Add `GET settings/entries?query=scope==mod-users-bl and (key==a or key==b)&limit=` to the existing `integration/settings/SettingsClient` and `SettingsService`. The result is a `Map<key,value>`. The existing `base-url` call is unchanged.
- `PasswordResetService` and `ForgottenUsernamePasswordService` ask mod-settings first. They query mod-configuration only for the codes that mod-settings did not return, and the existing defaults and validation still apply (expiration cap, field-split regex).
- Descriptor `descriptors/ModuleDescriptor-template.json`:
  - Add `settings 1.1` to `requires`; keep `configuration 2.0`.
  - On the three handlers that use configuration, add `mod-settings.entries.collection.get` and `mod-settings.global.read.mod-users-bl.config.manage`.
  - Define permission sets for `mod-settings.global.read.mod-users-bl.config.manage` and `mod-settings.global.write.mod-users-bl.config.manage`. Names end with an action verb (for example `.manage`), following the mod-settings README.
- README: document both options (mod-settings preferred, mod-configuration fallback), with example POSTs and a key table. Add a NEWS.md v4.1.0 bullet `(MODUSERSKC-151)`.

## Acceptance criteria
1. When mod-settings returns a value for a key, that value is used and mod-configuration is not consulted for it.
2. When mod-settings returns no entry for a key, the mod-configuration value is used (fallback).
3. When neither source has a value, the existing defaults apply.
4. All keys in the table above are read from mod-settings. For forgotten-username/password, the alias fields come from mod-settings first.
5. The existing base-url lookup is unchanged.
6. The descriptor requires `settings 1.1` and keeps `configuration 2.0`. The three handlers carry the new permissions. The read and write permission sets are defined.
7. Unit tests cover settings-only, fallback, mixed and neither. Wiremock ITs stub `/settings/entries` and keep the mod-configuration fallback stubs.
8. The README and NEWS are updated.

## Non-goals
- Removing ConfigurationClient/ConfigurationService or the `configuration` interface requirement.
- A data migration tool that copies mod-configuration rows into mod-settings.
- Changing the base-url lookup or the password-reset business rules.
- Changing the reset and forgotten-password API contracts.
- Settings for modules other than mod-users-bl scope.
