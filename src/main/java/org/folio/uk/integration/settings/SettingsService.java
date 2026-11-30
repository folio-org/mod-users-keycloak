package org.folio.uk.integration.settings;

import static java.util.Optional.ofNullable;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.folio.uk.integration.settings.model.BaseUrlResponse;
import org.folio.uk.integration.settings.model.SettingsEntry;
import org.folio.uk.service.PasswordResetSetting;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class SettingsService {

  private final SettingsClient settingsClient;

  public Optional<String> getBaseUrl() {
    var response = settingsClient.getBaseUrl();
    return ofNullable(response)
      .map(BaseUrlResponse::baseUrl)
      .filter(StringUtils::isNotBlank);
  }

  /**
   * Reads entries of scope mod-users-bl for the given keys. Entries with null values are skipped.
   */
  public Map<String, String> getSettings(Collection<String> keys) {
    var result = new HashMap<String, String>();
    if (keys.isEmpty()) {
      return result;
    }
    var keysQuery = keys.stream().map(key -> "key==" + key).collect(Collectors.joining(" or "));
    var query = "scope==" + PasswordResetSetting.SCOPE + " and (" + keysQuery + ")";
    var response = settingsClient.getEntries(query, keys.size());
    if (response == null || response.items() == null) {
      return result;
    }
    for (SettingsEntry item : response.items()) {
      if (item != null && item.key() != null && item.value() != null) {
        result.put(item.key(), item.value());
      }
    }
    return result;
  }
}
