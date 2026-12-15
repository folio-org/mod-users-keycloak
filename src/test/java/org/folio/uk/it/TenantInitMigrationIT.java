package org.folio.uk.it;

import static org.assertj.core.api.Assertions.assertThat;
import static org.folio.uk.support.TestConstants.TENANT_NAME;

import java.util.List;
import org.folio.test.extensions.impl.WireMockAdminClient.RequestCriteria;
import org.folio.test.types.IntegrationTest;
import org.folio.uk.base.BaseIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;

@IntegrationTest
class TenantInitMigrationIT extends BaseIntegrationTest {

  @Test
  void tenantEnable_positive_postsOnlyEligibleEntriesWithOkapiHeaders() {
    var stubs = List.of(
      "wiremock/stubs/config/get-usersbl-entries-migration.json",
      "wiremock/stubs/settings/get-entries-empty.json",
      "wiremock/stubs/settings/post-entries-reset-path.json",
      "wiremock/stubs/settings/post-entries-phone-number.json",
      "wiremock/stubs/settings/post-entries-email.json");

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

  private static int count(HttpMethod method, String urlPath) {
    return wmAdminClient.requestCount(RequestCriteria.builder().method(method).urlPath(urlPath).build());
  }
}
