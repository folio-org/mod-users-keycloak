package org.folio.uk.it;

import static org.assertj.core.api.Assertions.assertThat;
import static org.folio.uk.support.TestConstants.TENANT_NAME;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import lombok.SneakyThrows;
import org.folio.test.extensions.impl.WireMockAdminClient.RequestCriteria;
import org.folio.test.types.IntegrationTest;
import org.folio.uk.base.BaseIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@IntegrationTest
class TenantInitMigrationIT extends BaseIntegrationTest {

  private static final String DESCRIPTOR = "descriptors/ModuleDescriptor-template.json";
  private static final List<String> TENANT_PERMISSIONS = List.of(
    "configuration.entries.collection.get",
    "mod-settings.entries.item.post",
    "mod-settings.entries.collection.get",
    "mod-settings.global.read.mod-users-keycloak.config.manage",
    "mod-settings.global.write.mod-users-keycloak.config.manage");

  @Test
  void tenantEnable_positive_postsOnlyEligibleEntriesWithOkapiHeaders() {
    var stubs = List.of(
      "wiremock/stubs/config/get-usersbl-entries-migration.json",
      "wiremock/stubs/settings/get-entries-migration-existing-host.json",
      "wiremock/stubs/settings/post-entries-reset-path.json",
      "wiremock/stubs/settings/post-entries-forgotten-username.json",
      "wiremock/stubs/settings/post-entries-forgotten-password.json");

    // Stubs match tenant and token headers and POST bodies, so any other request is unmatched and fails enableTenant.
    try {
      enableTenant(TENANT_NAME, stubs, () -> {
        assertThat(count(HttpMethod.GET, "/configurations/entries")).isEqualTo(1);
        assertThat(count(HttpMethod.GET, "/settings/entries")).isEqualTo(1);
        assertThat(count(HttpMethod.POST, "/settings/entries")).isEqualTo(3);
      });
    } finally {
      removeTenant(TENANT_NAME);
    }
  }

  @Test
  void tenantEnable_positive_settingsForbiddenDoesNotFailTenantCall() {
    var stubs = List.of(
      "wiremock/stubs/config/get-usersbl-entries-migration.json",
      "wiremock/stubs/settings/get-entries-empty.json",
      "wiremock/stubs/settings/post-entries-forbidden.json");

    try {
      enableTenant(TENANT_NAME, stubs, () ->
        assertThat(count(HttpMethod.POST, "/settings/entries")).isEqualTo(3));
    } finally {
      removeTenant(TENANT_NAME);
    }
  }

  @Test
  @SneakyThrows
  void tenantHandler_positive_declaresMigrationPermissions() {
    JsonNode descriptor = new ObjectMapper().readTree(new File(DESCRIPTOR));
    var permissions = new ArrayList<String>();
    for (var provided : descriptor.get("provides")) {
      if (!"_tenant".equals(provided.get("id").asText())) {
        continue;
      }
      for (var handler : provided.get("handlers")) {
        if ("/_/tenant".equals(handler.get("pathPattern").asText())) {
          handler.get("modulePermissions").forEach(node -> permissions.add(node.asText()));
        }
      }
    }

    assertThat(permissions).containsExactlyInAnyOrderElementsOf(TENANT_PERMISSIONS);
  }

  private static int count(HttpMethod method, String urlPath) {
    return wmAdminClient.requestCount(RequestCriteria.builder().method(method).urlPath(urlPath).build());
  }
}
