package org.folio.uk.service;

import static org.folio.uk.service.ForgottenUsernamePasswordService.FORGOTTEN_PASSWORD_ALIASES;
import static org.folio.uk.service.ForgottenUsernamePasswordService.MODULE_NAME_CONFIG;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.apache.commons.lang3.StringUtils;
import org.folio.spring.FolioExecutionContext;
import org.folio.uk.integration.configuration.ConfigurationService;
import org.folio.uk.integration.configuration.model.Config;
import org.folio.uk.integration.settings.SettingsService;
import org.springframework.stereotype.Service;

/**
 * Copies eligible USERSBL mod-configuration entries into mod-settings during tenant init. Existing mod-settings
 * entries are never overwritten and any failure is only logged.
 */
@Log4j2
@Service
@RequiredArgsConstructor
public class ConfigurationToSettingsMigrationService {

  private final ConfigurationService configurationService;
  private final SettingsService settingsService;
  private final FolioExecutionContext folioExecutionContext;

  public void migrate() {
    try {
      var valuesToMigrate = getValuesToMigrate();
      var candidates = buildSettings(valuesToMigrate);
      var existingKeys = settingsService.getExistingKeys(candidates.keySet());
      candidates.entrySet()
        .stream()
        .filter(entry -> !existingKeys.contains(entry.getKey()))
        .forEach(entry -> createQuietly(entry.getKey(), entry.getValue()));
    } catch (RuntimeException e) {
      log.warn("Failed to migrate mod-configuration entries to mod-settings for tenant {}: {}",
        folioExecutionContext.getTenantId(), e.getMessage());
    }
  }

  private void createQuietly(String key, String value) {
    try {
      settingsService.createEntry(key, value);
    } catch (RuntimeException e) {
      log.warn("Failed to migrate setting {} to mod-settings for tenant {}", key,
        folioExecutionContext.getTenantId(), e);
    }
  }

  private Map<String, String> getValuesToMigrate() {
    return configurationService.getEntries(MODULE_NAME_CONFIG)
      .stream()
      .filter(config -> Boolean.TRUE.equals(config.getEnabled()))
      .filter(config -> config.getCode() != null && StringUtils.isNotBlank(config.getValue()))
      .collect(Collectors.toMap(Config::getCode, Config::getValue, (first, second) -> second));
  }

  /**
   * Maps legacy codes to mod-settings keys. The forgotten username/password aliases keep their legacy code as key.
   */
  private static Map<String, String> buildSettings(Map<String, String> valuesToMigrate) {
    return Stream.concat(
        PasswordResetSetting.all().stream().map(setting -> Map.entry(setting.name(), setting.getKey())),
        FORGOTTEN_PASSWORD_ALIASES.stream().map(alias -> Map.entry(alias, alias)))
      .filter(codeAndKey -> valuesToMigrate.containsKey(codeAndKey.getKey()))
      .collect(Collectors.toMap(Map.Entry::getValue, codeAndKey -> valuesToMigrate.get(codeAndKey.getKey()),
        (first, second) -> second, LinkedHashMap::new));
  }
}
