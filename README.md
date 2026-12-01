# mod-users-keycloak

Copyright (C) 2023-2023 The Open Library Foundation

This software is distributed under the terms of the Apache License,
Version 2.0. See the file "[LICENSE](LICENSE)" for more information.

## Table of contents

* [Introduction](#introduction)
  * [ModuleDescriptor](#moduledescriptor)
* [API documentation](#api-documentation)
* [Environment Variables](#environment-variables)
  * [Kafka environment variables](#kafka-environment-variables)
    * [Kafka tenant filtering](#kafka-tenant-filtering)
  * [System User Environment Variables](#system-user-environment-variables)
  * [Secure storage environment variables](#secure-storage-environment-variables)
    * [AWS-SSM](#aws-ssm)
    * [Vault](#vault)
    * [Folio Secure Store Proxy (FSSP)](#folio-secure-store-proxy-fssp)
  * [Keycloak environment variables](#keycloak-environment-variables)
  * [mod-settings and mod-configuration properties](#mod-settings-and-mod-configuration-properties)
* [Loading of client IDs/secrets](#loading-of-client-idssecrets)

## Introduction

mod-users-keycloak orchestrates user operations across FOLIO (mod-users) and Keycloak, ensuring that changes made to users who authenticate into FOLIO — librarians, staff, admins, etc. — are applied consistently in both systems.

FOLIO (mod-users) contains records for all users, including patrons and other individuals who exist in the system but never log in. Keycloak, by contrast, only contains records (AuthUsers) for users who actually authenticate. When creating, updating, or deleting users who log into FOLIO, these operations should go through mod-users-keycloak so that both sides stay in sync. Using the mod-users APIs directly for these users risks inconsistencies — for example, updating a user's externalSystemId in mod-users without updating the corresponding Keycloak record could break authentication (native or SSO).

Note: mod-users-keycloak does not implement a general user query endpoint. To search or list users, use mod-users directly (GET /users?query=...), which will return a complete set of results across all user types.

### ModuleDescriptor

See the built `target/ModuleDescriptor.json` for the interfaces that this module
requires and provides, the permissions, and the additional module metadata.

## API documentation

API documentation can be generated with the following command:

```shell
mvn clean generate-sources
```

After that the documentation will be available in `target/docs/mod-users-keycloakindex.html`

## Environment Variables

| Name                             | Default value              | Required | Description                                                                                                                          |
|:---------------------------------|:---------------------------|:--------:|:-------------------------------------------------------------------------------------------------------------------------------------|
| DB_HOST                          | localhost                  |  false   | Postgres hostname                                                                                                                    |
| DB_PORT                          | 5432                       |  false   | Postgres port                                                                                                                        |
| DB_USERNAME                      | postgres                   |  false   | Postgres username                                                                                                                    |
| DB_PASSWORD                      | postgres                   |  false   | Postgres username password                                                                                                           |
| DB_DATABASE                      | postgres                   |  false   | Postgres database name                                                                                                               |
| DB_CONNECTION_TIMEOUT            | 30000                      |  false   | Maximum time in milliseconds a caller waits for a connection from the Hikari pool.                                                   |
| DB_IDLE_TIMEOUT                  | 600000                     |  false   | Maximum time in milliseconds an idle connection stays in the Hikari pool before it is retired.                                       |
| DB_KEEPALIVE_TIME                | 0                          |  false   | Interval in milliseconds at which Hikari pings idle connections to keep them alive. `0` disables keepalive.                          |
| DB_MAX_LIFETIME                  | 1800000                    |  false   | Maximum lifetime in milliseconds of a pooled connection. Connections are retired before this age, so they are re-established after a database restart. |
| DB_VALIDATION_TIMEOUT            | 5000                       |  false   | Maximum time in milliseconds Hikari waits for a connection validation check.                                                         |
| DB_MAXPOOLSIZE                   | 10                         |  false   | Maximum number of connections in the Hikari pool.                                                                                    |
| DB_MINIMUM_IDLE                  | 10                         |  false   | Minimum number of idle connections Hikari keeps in the pool.                                                                         |
| DB_INITIALIZATION_FAIL_TIMEOUT   | 30000                      |  false   | Time in milliseconds Hikari waits for the first database connection at startup before failing pool initialization.                  |
| DB_LEAK_DETECTION_THRESHOLD      | 60000                      |  false   | Time in milliseconds after which Hikari logs a warning for a connection that is not returned to the pool.                            |
| KC_URL                           | -                          |   true   | Keycloak URL used to perform HTTP requests by `KeycloakClient`.                                                                      |
| KC_ADMIN_CLIENT_ID               | folio-backend-admin-client |   true   | Keycloak client id                                                                                                                   |
| KC_ADMIN_GRANT_TYPE              | client_credentials         |  false   | Defines grant type for issuing Keycloak token                                                                                        |
| KC_PASSWORD_RESET_CLIENT_ID      | password-reset-client      |  false   | Keycloak password reset client                                                                                                       |
| KC_ADMIN_TOKEN_TTL               | 60s                        |  false   | ttl value for Keycloak token to persist in cache                                                                                     |
| KC_CONFIG_TTL                    | 3600s                      |  false   | Client credentials expiration timeout                                                                                                |
| KC_LOGIN_CLIENT_SUFFIX           | -login-application         |  false   | Suffix of a Keycloak client who owns the authorization resources. It is used as `audience` for keycloak when evaluating permissions. |
| MIGRATION_BATCH_SIZE             | 20                         |  false   | Batch size for user migration. Max value is 50                                                                                       |
| IDP_MIGRATION_BATCH_SIZE         | 20                         |  false   | Batch size for user identity provider (IDP) linking migration. Max value is 50                                                       |
| DEFAULT_PASSWORDS_ON_MIGRATION   | false                      |  false   | If specified to true migrated user’s password being set to their username otherwise migrated users not having any credentials set    |
| INCLUDE_ONLY_VISIBLE_PERMISSIONS | false                      |  false   | Defines if onlyVisible (UI permissions/permission-set names) will be returned using `_self` endpoint                                 |
| SINGLE_TENANT_UX                 | false                      |  false   | Defines if the module is running in single tenant UX mode                                                                            |
| IDENTITY_PROVIDER_SUFFIX         | -keycloak-oidc             |  false   | Suffix of a Keycloak OIDC identity provider who will perform federated authentication requests. Used if SINGLE_TENANT_UX is enabled  |
| OKAPI_URL                        | http://sidecar:8081        |  false   | Okapi url                                                                                                                            |
| MODULE_VERSION                   | -                          |  false   | Deployed module version. Required for mixed-version deployments and must exactly match `MODULE_VERSION` in the associated sidecar.   |

### Kafka environment variables

| Name                                | Default value                                                             | Required | Description                                                                                                                                                |
|:------------------------------------|:--------------------------------------------------------------------------|:--------:|:-----------------------------------------------------------------------------------------------------------------------------------------------------------|
| KAFKA_HOST                          | kafka                                                                     |  false   | Kafka broker hostname                                                                                                                                      |
| KAFKA_PORT                          | 9092                                                                      |  false   | Kafka broker port                                                                                                                                          |
| KAFKA_SECURITY_PROTOCOL             | PLAINTEXT                                                                 |  false   | Kafka security protocol used to communicate with brokers (SSL or PLAINTEXT)                                                                                |
| KAFKA_SSL_KEYSTORE_LOCATION         | -                                                                         |  false   | The location of the Kafka key store file. This is optional for client and can be used for two-way authentication for client.                               |
| KAFKA_SSL_KEYSTORE_PASSWORD         | -                                                                         |  false   | The store password for the Kafka key store file. This is optional for client and only needed if 'ssl.keystore.location' is configured.                     |
| KAFKA_SSL_TRUSTSTORE_LOCATION       | -                                                                         |  false   | The location of the Kafka trust store file.                                                                                                                |
| KAFKA_SSL_TRUSTSTORE_PASSWORD       | -                                                                         |  false   | The password for the Kafka trust store file. If a password is not set, trust store file configured will still be used, but integrity checking is disabled. |
| KAFKA_SYS_USER_TOPIC_RETRY_DELAY    | 1s                                                                        |  false   | `system-user` topic retry delay if tenant is not initialized                                                                                               |
| KAFKA_SYS_USER_TOPIC_RETRY_ATTEMPTS | 9223372036854775807                                                       |  false   | `system-user` topic retry attempts if tenant is not initialized (default value is Long.MAX_VALUE ~= infinite amount of retries)                            |
| KAFKA_SYS_USER_TOPIC_PATTERN        | `(${application.environment}\.)(.*\.)mgr-tenant-entitlements.system-user` |  false   | Topic pattern for `system-user` topic filled by mgr-tenants-entitlement                                                                                    |
| KAFKA_SYS_USER_ROLE_RETRY_ATTEMPTS  | 60                                                                        |  false   | Number of retry attempts to upsert loadable roles and assign it to (module) system user                                                                    |
| KAFKA_SYS_USER_ROLE_RETRY_DELAY     | 5s                                                                        |  false   | Duration between retry attempts (with time unit suffix) to upsert loadable roles and assign it to (module) system user                                     |
| KAFKA_USER_TOPIC_PATTERN            | `(${application.environment}\.)(.*\.)users.users`                         |  false   | Topic pattern for `users` topic filled by mod-users                                                                                                        |
| KAFKA_USER_TOPIC_CONCURRENCY        | 3                                                                         |  false   | Number of concurrent consumer threads for the `users` topic listener                                                                                       |
| KAFKA_USER_TOPIC_RETRY_ATTEMPTS     | 9223372036854775807                                                       |  false   | `users` topic retry attempts on transient failures (default value is Long.MAX_VALUE ~= infinite amount of retries)                                         |
| KAFKA_USER_TOPIC_RETRY_DELAY        | 1s                                                                        |  false   | `users` topic retry delay on transient failures                                                                                                            |
| KAFKA_TENANT_FILTER_ENABLED         | false                                                                     |  false   | Enables marker-table-based Kafka tenant filtering. Set to `true` in mixed-version deployments.                                                            |
| EVENT_CONFIRMATION_ENABLED          | false                                                                     |  false   | Enable publishing of system-user event processing outcomes (SUCCESS/FAILURE) to the resource-result topic                                                  |
| EVENT_CONFIRMATION_TOPIC            | `${ENV}.mgr-tenant-entitlements.resource-result`                          |  false   | Kafka topic for publishing system-user event confirmation results                                                                                          |

#### Kafka tenant filtering

In a mixed-version deployment, multiple versions of the module consume the same `system-user` and `user` topics, each
using a separate consumer group identified by the module version. Each version processes events only for tenants
initialized by that version.

##### How it works

1. During tenant initialization, the module stores its full module ID,
   `<spring.application.name>-<spring.application.version>`, in the tenant’s `tenant_module_version` table.
2. Events are processed when the recorded module ID matches the running version.
3. Events owned by another module version are skipped.

When `KAFKA_TENANT_FILTER_ENABLED=true`, `MarkerTableBasedTenantAwareMessageFilter` reads the tenant from the
`x-okapi-tenant` Kafka header, falling back to `folio.tenantId`, and skips the message when the recorded module ID
belongs to another version.

`MODULE_VERSION` (`spring.application.version`) must exactly match the value supplied to the module's
associated sidecar container.

### System User Environment Variables

| Name                          | Default value                    | Required | Description                                                            |
|:------------------------------|:---------------------------------|:--------:|:-----------------------------------------------------------------------|
| SYSTEM_USER_USERNAME_TEMPLATE | {tenantId}-system-user           |  false   | System user username template, used to generate system user `username` |
| SYSTEM_USER_EMAIL_TEMPLATE    | {tenantId}-system-user@folio.org |  false   | System user email template, used to generate system user `email`.      |
| SYSTEM_USER_ROLE              | System                           |  false   | System user role name. It will be assigned on tenant initialization    |
| SYSTEM_USER_PASSWORD_LENGTH   | 32                               |  false   | Batch size for user migration. Max value is 50                         |
| SYSTEM_USER_RETRY_COUNT       | 10                               |  false   | Number of retry attempts to create a system user                       |
| SYSTEM_USER_RETRY_DELAY       | 250                              |  false   | Amount of milliseconds between retry attempts                          |

### Secure storage environment variables

| Name                | Default value | Description                                                                                                                                                    |
|:--------------------|:--------------|:---------------------------------------------------------------------------------------------------------------------------------------------------------------|
| SECURE_STORE_ENV    | folio         | First segment of the secure store key, for example `prod` or `test`. Defaults to `folio`. In Ramsons and Sunflower defaults to ENV with fall-back `folio`.     |

#### AWS-SSM

Required when `SECRET_STORE_TYPE=AWS_SSM`

| Name                                          | Default value | Description                                                                                                                                                    |
|:----------------------------------------------|:--------------|:---------------------------------------------------------------------------------------------------------------------------------------------------------------|
| SECRET_STORE_AWS_SSM_REGION                   | -             | The AWS region to pass to the AWS SSM Client Builder. If not set, the AWS Default Region Provider Chain is used to determine which region to use.              |
| SECRET_STORE_AWS_SSM_USE_IAM                  | true          | If true, will rely on the current IAM role for authorization instead of explicitly providing AWS credentials (access_key/secret_key)                           |
| SECRET_STORE_AWS_SSM_ECS_CREDENTIALS_ENDPOINT | -             | The HTTP endpoint to use for retrieving AWS credentials. This is ignored if useIAM is true                                                                     |
| SECRET_STORE_AWS_SSM_ECS_CREDENTIALS_PATH     | -             | The path component of the credentials endpoint URI. This value is appended to the credentials endpoint to form the URI from which credentials can be obtained. |

#### Vault

Required when `SECRET_STORE_STORE_TYPE=VAULT`

| Name                                    | Default value | Description                                                                         |
|:----------------------------------------|:--------------|:------------------------------------------------------------------------------------|
| SECRET_STORE_VAULT_TOKEN                | -             | token for accessing vault, may be a root token                                      |
| SECRET_STORE_VAULT_ADDRESS              | -             | the address of your vault                                                           |
| SECRET_STORE_VAULT_ENABLE_SSL           | false         | whether or not to use SSL                                                           |
| SECRET_STORE_VAULT_PEM_FILE_PATH        | -             | the path to an X.509 certificate in unencrypted PEM format, using UTF-8 encoding    |
| SECRET_STORE_VAULT_KEYSTORE_PASSWORD    | -             | the password used to access the JKS keystore (optional)                             |
| SECRET_STORE_VAULT_KEYSTORE_FILE_PATH   | -             | the path to a JKS keystore file containing a client cert and private key            |
| SECRET_STORE_VAULT_TRUSTSTORE_FILE_PATH | -             | the path to a JKS truststore file containing Vault server certs that can be trusted |

#### Folio Secure Store Proxy (FSSP)

Required when `SECRET_STORE_TYPE=FSSP`

| Name                                   | Default value         | Description                                          |
|:---------------------------------------|:----------------------|:-----------------------------------------------------|
| SECRET_STORE_FSSP_ADDRESS              | -                     | The address (URL) of the FSSP service.               |
| SECRET_STORE_FSSP_SECRET_PATH          | secure-store/entries  | The path in FSSP where secrets are stored/retrieved. |
| SECRET_STORE_FSSP_ENABLE_SSL           | false                 | Whether to use SSL when connecting to FSSP.          |
| SECRET_STORE_FSSP_TRUSTSTORE_PATH      | -                     | Path to the truststore file for SSL connections.     |
| SECRET_STORE_FSSP_TRUSTSTORE_FILE_TYPE | -                     | The type of the truststore file (e.g., JKS, PKCS12). |
| SECRET_STORE_FSSP_TRUSTSTORE_PASSWORD  | -                     | The password for the truststore file.                |

### Keycloak environment variables

Keycloak all configuration properties: https://www.keycloak.org/server/all-config

| Name                              | Description                                                                                                                                                                |
|:----------------------------------|:---------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| KC_HOSTNAME                       | Keycloak hostname, will be added to returned endpoints, for example for openid-configuration                                                                               |
| KC_ADMIN                          | Initial admin username                                                                                                                                                     |
| KC_ADMIN_PASSWORD                 | Initial admin password                                                                                                                                                     |
| KC_DB                             | Database type                                                                                                                                                              |
| KC_DB_URL_DATABASE                | Sets the database name of the default JDBC URL of the chosen vendor. If the DB_URL option is set, this option is ignored.                                                  |
| KC_DB_URL_HOST                    | Sets the hostname of the default JDBC URL of the chosen vendor. If the DB_URL option is set, this option is ignored.                                                       |
| KC_DB_URL_PORT                    | Sets the port of the default JDBC URL of the chosen vendor. If the DB_URL option is set, this option is ignored.                                                           |
| KC_DB_USERNAME                    | Database Username                                                                                                                                                          |
| KC_DB_PASSWORD                    | Database Password                                                                                                                                                          |
| KC_PROXY                          | The proxy address forwarding mode if the server is behind a reverse proxy. Possible values are: edge, reencrypt, passthrough. https://www.keycloak.org/server/reverseproxy |
| KC_HOSTNAME_STRICT                | Disables dynamically resolving the hostname from request headers. Should always be set to true in production, unless proxy verifies the Host header.                       |
| KC_HOSTNAME_PORT                  | The port used by the proxy when exposing the hostname. Set this option if the proxy uses a port other than the default HTTP and HTTPS ports. Defaults to -1.               |
| KC_CLIENT_TLS_ENABLED             | Enables TLS for keycloak clients.                                                                                                                                          |
| KC_CLIENT_TLS_TRUSTSTORE_PATH     | Truststore file path for keycloak clients.                                                                                                                                 |
| KC_CLIENT_TLS_TRUSTSTORE_PASSWORD | Truststore password for keycloak clients.                                                                                                                                  |
| KC_CLIENT_TLS_TRUSTSTORE_TYPE     | Truststore file type for keycloak clients.                                                                                                                                 |

### mod-settings properties

Password reset and forgotten username/password properties are read from `mod-settings` (scope `mod-users-keycloak`). When a
key has no entry, the default value is used. The module no longer reads `mod-configuration` at runtime.

#### Tenant-init migration from mod-configuration

On every tenant enable/upgrade (`POST /_/tenant`) the module copies eligible `mod-configuration` entries (module
`USERSBL`) into `mod-settings`, as the last step of tenant initialization:

* only enabled entries with a non-blank value and a known code are copied; the legacy code to key mapping is in the
  table below;
* the forgotten username/password aliases (`userName`, `phoneNumber`, `email`) are merged, comma separated, into
  `forgottenUsernameFields`/`forgottenPasswordFields`, using only the enabled aliases;
* a key that already exists in `mod-settings` is never overwritten, so the migration is idempotent and is retried on
  each upgrade; there is no done-marker;
* any failure (for example `mod-configuration` unavailable or a `403` from `mod-settings`) is only logged as a warning
  and never fails the tenant call.

The `_tenant` handler needs `configuration.entries.collection.get`, `mod-settings.entries.item.post`,
`mod-settings.entries.collection.get` and `mod-settings.global.write.mod-users-keycloak.config.manage`; `configuration` stays in
`requires` so that mod-configuration is entitled before this module and its data can be migrated during tenant init.

#### mod-settings

Request example:

```HTTP
POST /settings/entries HTTP/1.1
Host: <gateway>
x-okapi-tenant: <tenant_name>
x-okapi-token: <auth-token>

{
  "scope": "mod-users-keycloak",
  "key": "resetPasswordLinkExpirationTime",
  "value": "24"
}
```

| Key                                   | Legacy mod-configuration code               | Description                                                                                                                                                                       |
|:--------------------------------------|:--------------------------------------------|:----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| resetPasswordPath                     | RESET_PASSWORD_UI_PATH                      | Reset password UI path                                                                                                                                                            |
| forgotPasswordPath                    | FORGOT_PASSWORD_UI_PATH                     | Forgot password UI path                                                                                                                                                           |
| resetPasswordLinkExpirationTime       | RESET_PASSWORD_LINK_EXPIRATION_TIME         | Reset link expiration duration                                                                                                                                                    |
| resetPasswordLinkExpirationUnitOfTime | RESET_PASSWORD_LINK_EXPIRATION_UNIT_OF_TIME | Reset link expiration unit                                                                                                                                                        |
| putResetTokenInQueryParams            | PUT_RESET_TOKEN_IN_QUERY_PARAMS             | `true` to pass the token as a query parameter                                                                                                                                     |
| forgottenUsernameFields               | userName/phoneNumber/email aliases          | User field paths used to locate a user for forgotten username, separated by any non `[\w.]` characters, e.g. `personal.email,personal.phone`. Replaces the whole alias list.     |
| forgottenPasswordFields               | userName/phoneNumber/email aliases          | Same as above, for forgotten password, e.g. `personal.email,personal.phone,username`                                                                                              |

The host of the reset and forgot-password links comes from mod-settings `GET /base-url` (MODUSERSKC-140), not from an entry in this table.

Required permissions: `mod-settings.global.read.mod-users-keycloak.config.manage` to read and
`mod-settings.global.write.mod-users-keycloak.config.manage` to write entries.

#### Default values

| Key                                   |   Default value    | Description                                                                                                                                       |
|:--------------------------------------|:------------------:|:--------------------------------------------------------------------------------------------------------------------------------------------------|
| resetPasswordPath                     |  /reset-password   | UI path, added to the base URL; default comes from application property `reset-password.ui-path.default`                                          |
| resetPasswordLinkExpirationTime       |         24         | A duration value when the reset password token will be expired                                                                                    |
| resetPasswordLinkExpirationUnitOfTime |       hours        | A duration unit when the reset password token will be expired                                                                                     |
| putResetTokenInQueryParams            |       false        | Defines if reset token will be included in the path (if value is not set or set as `false`) or as a query parameter (if value is set to a `true`) |
| forgotPasswordPath                    |  /forgot-password  | UI path, added to the base URL; default comes from application property `forgot-password.ui-path.default`                                         |

## Loading of client IDs/secrets

The module pulls client_secret for client_id from AWS Parameter store, Vault or other reliable secret storages when they
are required for login. The credentials are cached for 3600s.
