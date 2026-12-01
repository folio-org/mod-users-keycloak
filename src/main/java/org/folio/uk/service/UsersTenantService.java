package org.folio.uk.service;

import org.folio.integration.kafka.consumer.filter.TenantModuleVersionService;
import org.folio.spring.FolioExecutionContext;
import org.folio.spring.liquibase.FolioSpringLiquibase;
import org.folio.spring.service.TenantService;
import org.folio.tenant.domain.dto.TenantAttributes;
import org.folio.uk.integration.kafka.KafkaAdminService;
import org.folio.uk.integration.keycloak.KeycloakRealmManagementService;
import org.folio.uk.integration.keycloak.SystemUserService;
import org.folio.uk.integration.keycloak.TokenService;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

@Service
public class UsersTenantService extends TenantService {

  private final SystemUserService systemUserService;
  private final TokenService tokenService;
  private final KafkaAdminService kafkaAdminService;
  private final KeycloakRealmManagementService realmService;
  private final TenantModuleVersionService tenantModuleVersionService;
  private final ConfigurationToSettingsMigrationService migrationService;

  public UsersTenantService(
    JdbcTemplate jdbcTemplate,
    FolioExecutionContext context,
    FolioSpringLiquibase folioSpringLiquibase,
    SystemUserService systemUserService,
    TokenService tokenService,
    KafkaAdminService kafkaAdmin,
    KeycloakRealmManagementService realmService,
    TenantModuleVersionService tenantModuleVersionService,
    ConfigurationToSettingsMigrationService migrationService) {
    super(jdbcTemplate, context, folioSpringLiquibase);
    this.systemUserService = systemUserService;
    this.tokenService = tokenService;
    this.kafkaAdminService = kafkaAdmin;
    this.realmService = realmService;
    this.tenantModuleVersionService = tenantModuleVersionService;
    this.migrationService = migrationService;
  }

  @Override
  protected void afterTenantUpdate(TenantAttributes tenantAttributes) {
    tokenService.renewToken();
    systemUserService.create();
    realmService.setupRealm();
    kafkaAdminService.restartEventListeners();
    tenantModuleVersionService.markCurrentVersion();
    migrationService.migrate();
  }

  @Override
  protected void beforeTenantDeletion(TenantAttributes tenantAttributes) {
    tenantModuleVersionService.clear();
  }

  @Override
  protected void afterTenantDeletion(TenantAttributes tenantAttributes) {
    systemUserService.delete();
    realmService.cleanupRealm();
  }
}
