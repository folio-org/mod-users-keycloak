## Version `v4.1.0` (in progress)
### Changes:
* Users expiration field not working for eureka (MODUSERSKC-154)
* Delete the Log4j configuration so the logging settings are automatically inherited from `folio-spring-base`. (EUREKA-889)
* Upgrade dependencies for Kafka 4.2 compatibility in mod-users-keycloak (MODUSERSKC-161)
* Fix system-user password SSM key to match sidecar (MODUSERSKC-167)
* Avoid retrying system-user role assignment when the user-role relation already exists (MODUSERSKC-168)
* **Deprecated** users' `personal`->`preferredContactTypeId` field in favor of an array `personal`->`preferredContactTypeIds` ([MODUSERSKC-171](https://folio-org.atlassian.net/browse/MODUSERSKC-171))
* **Breaking** Requires `users v16.5`
* Provides `users-keycloak v1.1`
* Update mod-users-keycloak _self descriptor to require an access token (MODUSERSKC-165)
* Async entitlement processing feedback loop for system-user events (MODUSERSKC-133)
* Remove unimplemented `GET` and `DELETE /users-keycloak/users` endpoints and the `users-keycloak.collection.get` permission (MODUSERSKC-166)
* Fix `SYSTEM_USER_*` environment variables being ignored (MODUSERSKC-178)
* Add tests for `x-okapi-tenant` and `folio.tenantId` Kafka headers to published resource-result events (MODUSERSKC-176)
* Add marker-table-based Kafka tenant filtering for mixed-version deployments (MODUSERSKC-179)
* Add `loanAnonymizationPreference` to the user model ([MODUSERSKC-181](https://folio-org.atlassian.net/browse/MODUSERSKC-181))
* **Breaking** Requires `users v16.6`
* Provides `users-keycloak v1.2`
* Add DeployConfig.json following ADR-0013 module configuration management ([MODUSERSKC-172](https://folio-org.atlassian.net/browse/MODUSERSKC-172))
* Set the Keycloak `tenant_name` attribute to the current tenant during users migration instead of reading it from `/user-tenants` ([MODUSERSKC-80](https://folio-org.atlassian.net/browse/MODUSERSKC-80))
* Include forgotPasswordLink in create/reset password emails so "request a new link" works ([MODUSERSKC-180](https://folio-org.atlassian.net/browse/MODUSERSKC-180))
* Handle brief connectivity interruptions during Postgres reboots (EUREKA-935)
* Read password reset and forgotten username/password settings from mod-settings only; migrate eligible mod-configuration entries to mod-settings on tenant init (MODUSERSKC-151)
* The host of the reset password and forgot password links now comes from the mod-settings `base-url` instead of the mod-configuration `FOLIO_HOST` entry (MODUSERSKC-151)
* **Breaking** Requires `settings v1.1` (MODUSERSKC-151)
---

## Version `v4.0.0` (17.04.2026)
### Changes:
* Set application\_name in spring.datasource.url ([https://folio-org.atlassian.net/browse/MODUSERSKC-84](MODUSERSKC-84))
* Mask special CQL characters in user queries ([https://folio-org.atlassian.net/browse/MODUSERSKC-86](MODUSERSKC-86))
* Search users in all tenants when using "Forgot password" and "Forgot username" links ([https://folio-org.atlassian.net/browse/MODUSERSKC-83](MODUSERSKC-83))
* Default loadable roles for system users (MODUSERSKC-93)
* Introduce configuration for FSSP (APPPOCTOOL-59)
* Add missing fields to user DTO ([https://folio-org.atlassian.net/browse/MODUSERSKC-94](MODUSERSKC-94))
* SSO setting requires 'barcode' user attribute populated in Keycloak (MODUSERSKC-100)
* Use SECURE_STORE_ENV, not ENV, for secure store key (MODUSERSKC-99)
* Use query parameters for retrieving `/user-tenants` (MODUSERSKC-104)
* Cross-tenant multiple users have shared contact cannot receive password/username recovery email (MODUSERSKC-106)
* Improve logging and API for forgotten password and username endpoints (MODUSERSKC-111)
* Change log level from info to debug in some logging (MODUSERSKC-112)
* Adjust default behavior of _self endpoint to return ALL assigned permissions (MODUSERSKC-138)
* Migrate module build from Jenkins to the centralized GitHub Maven workflow (MODUSERSKC-139)
* Migrate to Spring Boot 4 (MODUSERSKC-108)
* Entitlement does not reliably create secret store secrets (MODUSERSKC-148)
* Filter Kafka messages by tenant entitlements (MODUSERSKC-144)
* Use GET /base-url to fetch FOLIO_HOST value (MODUSERSKC-140)
---

## Version `v3.0.0` (14.03.2025)
### Changes:
* PUB-SUB workaround for Eureka approach (MODUSERSKC-78)
* Create migration endpoint to create Keycloak IP links (MODUSERSKC-75)
* Upgrade Java to version 21 (MODUSERSKC-76)
* Link Keycloak users across realms (MODUSERSKC-71)
* Implement custom authenticator for Single Tenant UX login flow (KEYCLOAK-40)
* Add feature flag for setting default credentials (MODUSERSKC-68)
---

## Version `v2.0.0` (01.11.2024)
### Changes:
* Increase keycloak-admin-client to v25.0.6 (KEYCLOAK-24)
* Update role related enum values to upper case (MODUSERSKC-58)
* Add the permission `notify.users.item.post` (MODUSERSKC-57)
* Rename permission (MODPERMS-233)
---

## Version `v1.6.0` (24.09.2024)
### Changes:
*  Bumped up applications-poc-tools dependencies to 1.5.6 to support Hostname Verification for TLS connections
---

* ## Version `v1.5.3` (14.08.2024)
### Changes:
* Return proper response bodies for error cases on creation of Keycloak user - 404 + body in cause Folio user doesn't exist, 400 + body in case Folio user doesn't have a username (MODUSERSKC-48)
---

## Version `v1.5.2` (10.07.2024)
### Changes:
* Upgrade keycloak-client to v25.0.1 (KEYCLOAK-11)
* API to verify and ensure existence of Keycloak user records corresponding to Folio user records (MODUSERSKC-30)

---
## Version `v1.5.1` (20.06.2024)
### Changes:
* Fetched module system user instead of common system user for update and delete events (MODUSERSKC-11)
* Applied OkHttpClient creation from lib with support of keystore custom type and public trusted certs (APPPOCTOOL-20)
* Packed application into Docker Image and save to Image Store (RANCHER-1515)
* Added handling of delete and update system user events (MODUSERSKC-11)

---
## Version `v1.5.0` (25.05.2024)
### Changes:
* Added profile picture link to user personal (EUREKA-95)

---
## Version `v1.4.0` (16.04.2024)
### Changes:
* Added type to system user (MODUSERSKC-34)
* Added endpoint to resolve user permissions (MODUSERSKC-29)
* Protected endpoint by permissions (MODUSERSKC-29)
* Fixed NPE if config code or value is null (MODUSERSKC-37)

---
## Version `v1.3.0` (26.03.2024)
* Added eventual consistency for user update (MODUSERSKC-28).
* HTTPS access to Keycloak (MODUSERSKC-24).

---
## Version `v1.2.0` (27.02.2024)
### Changes:
* Added deleting policy and roles, capability on deleting user (MODROLESKC-126).
* Moved reset token to query params using mod-configuration (MODUSERSKC-12).
* Added env variable that controls _self endpoint permissions scope (MODUSERSKC-18).
