package org.folio.uk.it;

import static org.folio.uk.support.TestConstants.TENANT_NAME;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;
import org.folio.test.TestUtils;
import org.folio.test.extensions.WireMockStub;
import org.folio.test.types.IntegrationTest;
import org.folio.uk.base.BaseIntegrationTest;
import org.folio.uk.domain.dto.Identifier;
import org.folio.uk.service.PasswordResetService;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@IntegrationTest
public class ForgottenUsernamePasswordIT extends BaseIntegrationTest {

  @MockitoBean private PasswordResetService passwordResetService;

  @BeforeAll
  static void beforeAll() {
    enableTenant(TENANT_NAME);
  }

  @AfterAll
  static void afterAll() {
    removeTenant(TENANT_NAME);
  }

  @Test
  @WireMockStub(scripts = "/wiremock/stubs/users/query-test1-user.json")
  @WireMockStub(scripts = "/wiremock/stubs/settings/get-entries-empty.json")
  @WireMockStub(scripts = "/wiremock/stubs/config/get-forgottenData-configs.json")
  @WireMockStub(scripts = "/wiremock/stubs/user-tenants/query-users-notfound.json")
  public void postResetForgottenPassword_positive() throws Exception {
    attemptPost("/users-keycloak/forgotten/password", new Identifier().id("test1"))
      .andExpect(status().isNoContent());

    verify(passwordResetService).sendPasswordRestLink(UUID.fromString("d3958402-2f80-421b-a527-9933245a3556"));
  }

  @ParameterizedTest
  @CsvSource({
    "wiremock/stubs/users/query-users-notfound.json, unknownuser",
    "wiremock/stubs/users/query-user-multiplefound.json, twin1",
    "wiremock/stubs/users/query-inactive-user.json, userinactive"
  })
  void postResetForgottenPassword_negative(String userStub, String userId) throws Exception {
    wmAdminClient.addStubMapping(TestUtils.readString(userStub));
    wmAdminClient.addStubMapping(TestUtils.readString("wiremock/stubs/settings/get-entries-empty.json"));
    wmAdminClient.addStubMapping(TestUtils.readString("wiremock/stubs/config/get-forgottenData-configs.json"));
    wmAdminClient.addStubMapping(TestUtils.readString("wiremock/stubs/user-tenants/query-users-notfound.json"));

    attemptPost("/users-keycloak/forgotten/password", new Identifier().id(userId))
      .andExpect(status().isNoContent());

    verifyNoInteractions(passwordResetService);
  }

  @Test
  @WireMockStub(scripts = "/wiremock/stubs/notify/send-forgotten-username-notification.json")
  @WireMockStub(scripts = "/wiremock/stubs/users/query-test1-user.json")
  @WireMockStub(scripts = "/wiremock/stubs/settings/get-entries-empty.json")
  @WireMockStub(scripts = "/wiremock/stubs/config/get-forgottenData-configs.json")
  @WireMockStub(scripts = "/wiremock/stubs/user-tenants/query-users-notfound.json")
  public void postRecoverForgottenUsername_positive() throws Exception {
    attemptPost("/users-keycloak/forgotten/username", new Identifier().id("test1"))
      .andExpect(status().isNoContent());
  }

  @Test
  @WireMockStub(scripts = "/wiremock/stubs/users/query-user-multiplefound.json")
  @WireMockStub(scripts = "/wiremock/stubs/settings/get-entries-empty.json")
  @WireMockStub(scripts = "/wiremock/stubs/config/get-forgottenData-configs.json")
  @WireMockStub(scripts = "/wiremock/stubs/user-tenants/query-users-notfound.json")
  public void postRecoverForgottenUsername_negative_multipleUsersFound() throws Exception {
    attemptPost("/users-keycloak/forgotten/username", new Identifier().id("twin1"))
      .andExpect(status().isNoContent());
  }

  @Test
  @WireMockStub(scripts = "/wiremock/stubs/users/query-users-notfound.json")
  @WireMockStub(scripts = "/wiremock/stubs/settings/get-entries-empty.json")
  @WireMockStub(scripts = "/wiremock/stubs/config/get-forgottenData-configs.json")
  @WireMockStub(scripts = "/wiremock/stubs/user-tenants/query-users-notfound.json")
  void postRecoverForgottenUsername_negative_notFoundUser() throws Exception {
    attemptPost("/users-keycloak/forgotten/username", new Identifier().id("unknownuser"))
      .andExpect(status().isNoContent());
  }

  @Test
  @WireMockStub(scripts = "/wiremock/stubs/users/query-inactive-user.json")
  @WireMockStub(scripts = "/wiremock/stubs/settings/get-entries-empty.json")
  @WireMockStub(scripts = "/wiremock/stubs/config/get-forgottenData-configs.json")
  @WireMockStub(scripts = "/wiremock/stubs/user-tenants/query-users-notfound.json")
  public void postRecoverForgottenUsername_negative_inactiveUser() throws Exception {
    attemptPost("/users-keycloak/forgotten/username", new Identifier().id("userinactive"))
      .andExpect(status().isNoContent());
  }
}
