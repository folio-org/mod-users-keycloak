package org.folio.uk.service;

import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Set;
import org.folio.spring.FolioExecutionContext;
import org.folio.test.types.UnitTest;
import org.folio.uk.integration.configuration.ConfigurationService;
import org.folio.uk.integration.configuration.model.Config;
import org.folio.uk.integration.settings.SettingsService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.client.HttpClientErrorException;

@UnitTest
@ExtendWith(MockitoExtension.class)
class ConfigurationToSettingsMigrationServiceTest {

  private static final String MODULE = "USERSBL";

  @Mock private ConfigurationService configurationService;
  @Mock private SettingsService settingsService;
  @Mock private FolioExecutionContext folioExecutionContext;
  @InjectMocks private ConfigurationToSettingsMigrationService service;

  @Test
  void migrate_createsMappedKeysForEnabledEntries() {
    when(configurationService.getEntries(MODULE)).thenReturn(List.of(
      config("RESET_PASSWORD_UI_PATH", "/rp", true), config("FOLIO_HOST", "http://h", true)));
    when(settingsService.getExistingKeys(anyCollection())).thenReturn(Set.of());

    service.migrate();

    verify(settingsService).createEntry("resetPasswordPath", "/rp");
    verifyNoMoreInteractions(settingsService);
  }

  @Test
  void migrate_copiesForgottenAliasesAsSeparateSettings() {
    when(configurationService.getEntries(MODULE)).thenReturn(List.of(
      config("email", "personal.email", true), config("phoneNumber", "personal.phone, personal.mobilePhone", true),
      config("userName", "username", true)));
    when(settingsService.getExistingKeys(anyCollection())).thenReturn(Set.of());

    service.migrate();

    verify(settingsService).createEntry("email", "personal.email");
    verify(settingsService).createEntry("phoneNumber", "personal.phone, personal.mobilePhone");
    verify(settingsService).createEntry("userName", "username");
    verifyNoMoreInteractions(settingsService);
  }

  @Test
  void migrate_forgottenAliasesOnlyEnabledOnesCopied() {
    when(configurationService.getEntries(MODULE)).thenReturn(List.of(
      config("email", "personal.email", true), config("phoneNumber", "personal.phone", false),
      config("userName", "username", false)));
    when(settingsService.getExistingKeys(anyCollection())).thenReturn(Set.of());

    service.migrate();

    verify(settingsService).createEntry("email", "personal.email");
    verifyNoMoreInteractions(settingsService);
  }

  @Test
  void migrate_skipsDisabledNullBlankAndUnknownCodes() {
    when(configurationService.getEntries(MODULE)).thenReturn(List.of(
      config("RESET_PASSWORD_UI_PATH", "/rp", false), config("FORGOT_PASSWORD_UI_PATH", null, true),
      config("FOLIO_HOST", "http://h", true), config("UNKNOWN_CODE", "x", true),
      config("PUT_RESET_TOKEN_IN_QUERY_PARAMS", "true", null)));

    service.migrate();

    verify(settingsService, never()).createEntry(anyString(), anyString());
  }

  @Test
  void migrate_skipsKeysAlreadyInSettings() {
    when(configurationService.getEntries(MODULE)).thenReturn(List.of(
      config("RESET_PASSWORD_UI_PATH", "/rp", true),
      config("email", "personal.email", true)));
    when(settingsService.getExistingKeys(anyCollection()))
      .thenReturn(Set.of("resetPasswordPath"));

    service.migrate();

    verify(settingsService).createEntry("email", "personal.email");
    verify(settingsService, never()).createEntry("resetPasswordPath", "/rp");
  }

  @Test
  void migrate_rerunCreatesNothing() {
    when(configurationService.getEntries(MODULE)).thenReturn(List.of(
      config("RESET_PASSWORD_UI_PATH", "/rp", true), config("email", "personal.email", true)));
    when(settingsService.getExistingKeys(anyCollection()))
      .thenReturn(Set.of("resetPasswordPath", "email"));

    service.migrate();

    verify(settingsService, never()).createEntry(anyString(), anyString());
  }

  @Test
  void migrate_emptyConfigurations_doesNothing() {
    when(configurationService.getEntries(MODULE)).thenReturn(List.of());

    service.migrate();

    verify(settingsService, never()).createEntry(anyString(), anyString());
  }

  @Test
  void migrate_configurationFailure_logsAndDoesNotThrow() {
    when(configurationService.getEntries(MODULE)).thenThrow(new IllegalStateException("mod-configuration is down"));
    when(folioExecutionContext.getTenantId()).thenReturn("diku");

    service.migrate();

    verifyNoMoreInteractions(settingsService);
  }

  @Test
  void migrate_settingsPostForbidden_logsAndDoesNotThrow() {
    when(configurationService.getEntries(MODULE)).thenReturn(List.of(
      config("RESET_PASSWORD_UI_PATH", "/rp", true), config("email", "personal.email", true)));
    when(settingsService.getExistingKeys(anyCollection())).thenReturn(Set.of());
    doThrow(new HttpClientErrorException(HttpStatus.FORBIDDEN)).when(settingsService)
      .createEntry("email", "personal.email");
    when(folioExecutionContext.getTenantId()).thenReturn("diku");

    service.migrate();

    verify(settingsService).createEntry("resetPasswordPath", "/rp");
  }

  private static Config config(String code, String value, Boolean enabled) {
    return new Config().withModule(MODULE).withCode(code).withValue(value).withEnabled(enabled);
  }
}
