package org.folio.uk.service;

import static org.folio.uk.service.ForgottenUsernamePasswordService.FORGOTTEN_PASSWORD_ALIASES;
import static org.folio.uk.service.ForgottenUsernamePasswordService.FORGOTTEN_USERNAME_ALIASES;
import static org.folio.uk.service.ForgottenUsernamePasswordService.MODULE_NAME_CONFIG;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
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
      var valuesByCode = getEnabledValuesByCode();
      var candidates = buildSettings(valuesByCode);
      if (candidates.isEmpty()) {
        return;
      }
      var existingKeys = settingsService.getExistingKeys(candidates.keySet());
      for (var entry : candidates.entrySet()) {
        if (!existingKeys.contains(entry.getKey())) {
          createQuietly(entry.getKey(), entry.getValue());
        }
      }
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

  private Map<String, String> getEnabledValuesByCode() {
    List<Config> entries = configurationService.getEntries(MODULE_NAME_CONFIG);
    var result = new HashMap<String, String>();
    for (var config : entries) {
      if (Boolean.TRUE.equals(config.getEnabled()) && config.getCode() != null
        && StringUtils.isNotBlank(config.getValue())) {
        result.put(config.getCode(), config.getValue());
      }
    }
    return result;
  }

  private static Map<String, String> buildSettings(Map<String, String> valuesByCode) {
    var settings = new LinkedHashMap<String, String>();
    for (var setting : PasswordResetSetting.all()) {
      var value = valuesByCode.get(setting.getLegacyCode());
      if (value != null) {
        settings.put(setting.getKey(), value);
      }
    }
    putMerged(settings, PasswordResetSetting.FORGOTTEN_USERNAME_FIELDS_KEY, FORGOTTEN_USERNAME_ALIASES, valuesByCode);
    putMerged(settings, PasswordResetSetting.FORGOTTEN_PASSWORD_FIELDS_KEY, FORGOTTEN_PASSWORD_ALIASES, valuesByCode);
    return settings;
  }

  private static void putMerged(Map<String, String> settings, String key, List<String> aliases,
    Map<String, String> valuesByCode) {
    var merged = aliases.stream()
      .map(valuesByCode::get)
      .filter(StringUtils::isNotBlank)
      .reduce((first, second) -> first + "," + second);
    merged.ifPresent(value -> settings.put(key, value));
  }
}
