package org.folio.uk.integration.settings;

import static java.util.Optional.ofNullable;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.folio.uk.integration.settings.model.BaseUrlResponse;
import org.folio.uk.integration.settings.model.SettingsEntry;
import org.folio.uk.integration.settings.model.SettingsEntryRequest;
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
   * Reads entries of scope mod-users-keycloak for the given keys. Entries with null values are skipped.
   */
  public Map<String, String> getSettings(Collection<String> keys) {
    var result = new HashMap<String, String>();
    for (SettingsEntry item : findEntries(keys)) {
      if (item.value() != null) {
        result.put(item.key(), item.value());
      }
    }
    return result;
  }

  /**
   * Returns those of the given keys that already have an entry in scope mod-users-keycloak.
   */
  public Set<String> getExistingKeys(Collection<String> keys) {
    return findEntries(keys).stream().map(SettingsEntry::key).collect(Collectors.toSet());
  }

  /**
   * Creates a global entry of scope mod-users-keycloak.
   */
  public void createEntry(String key, String value) {
    settingsClient.createEntry(new SettingsEntryRequest(UUID.randomUUID(), PasswordResetSetting.SCOPE, key, value));
  }

  private List<SettingsEntry> findEntries(Collection<String> keys) {
    if (keys.isEmpty()) {
      return List.of();
    }
    var keysQuery = keys.stream().map(key -> "key==" + key).collect(Collectors.joining(" or "));
    var query = "scope==" + PasswordResetSetting.SCOPE + " and (" + keysQuery + ")";
    var response = settingsClient.getEntries(query, keys.size());
    if (response == null || response.items() == null) {
      return List.of();
    }
    return response.items().stream().filter(item -> item != null && item.key() != null).toList();
  }
}
