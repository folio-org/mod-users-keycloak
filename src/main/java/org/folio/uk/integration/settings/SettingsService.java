package org.folio.uk.integration.settings;

import static java.util.Optional.ofNullable;

import java.util.Collection;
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
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class SettingsService {

  private static final String USERS_KEYCLOAK_SETTINGS_SCOPE = "mod-users-keycloak.config.manage";

  private final SettingsClient settingsClient;

  public Optional<String> getBaseUrl() {
    var response = settingsClient.getBaseUrl();
    return ofNullable(response)
      .map(BaseUrlResponse::baseUrl)
      .filter(StringUtils::isNotBlank);
  }

  /**
   * Reads mod-settings entries of scope mod-users-keycloak.config.manage and returns them as a map of setting key to
   * setting value.
   *
   * <p>Example:
   * <pre>
   * resetPasswordPath -> "/reset-password"
   * "resetPasswordLinkExpirationTime" -> "24"
   * </pre>
   */
  public Map<String, String> getSettings(Collection<String> keys) {
    return findEntries(keys)
      .stream()
      .flatMap(entry -> entry.textValue().map(text -> Map.entry(entry.key(), text)).stream())
      .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue, (first, second) -> second));
  }

  /**
   * Returns those of the candidate keys that already have an entry in scope mod-users-keycloak.config.manage.
   *
   * <p>For example, with candidate keys {@code [resetPasswordPath, email]} and only {@code resetPasswordPath} already
   * stored, the result is {@code [resetPasswordPath]}.
   */
  public Set<String> getExistingKeys(Collection<String> candidateKeys) {
    return findEntries(candidateKeys).stream().map(SettingsEntry::key).collect(Collectors.toSet());
  }

  public void createEntry(String key, String value) {
    settingsClient.createEntry(new SettingsEntryRequest(UUID.randomUUID(), USERS_KEYCLOAK_SETTINGS_SCOPE, key, value));
  }

  private List<SettingsEntry> findEntries(Collection<String> keys) {
    if (keys.isEmpty()) {
      return List.of();
    }
    var keysQuery = keys.stream().map(key -> "key==" + key).collect(Collectors.joining(" or "));
    var query = "scope==" + USERS_KEYCLOAK_SETTINGS_SCOPE + " and (" + keysQuery + ")";
    var response = settingsClient.getEntries(query, keys.size());
    if (response == null || response.items() == null) {
      return List.of();
    }
    return response.items()
      .stream()
      .filter(item -> item != null && item.key() != null)
      .toList();
  }
}
