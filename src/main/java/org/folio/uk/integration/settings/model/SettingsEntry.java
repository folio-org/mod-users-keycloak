package org.folio.uk.integration.settings.model;

import java.util.Optional;

public record SettingsEntry(String key, Object value) {

  /**
   * Returns the value as text when it is a string, number or boolean; otherwise (null, array or object) empty.
   */
  public Optional<String> textValue() {
    return value instanceof String || value instanceof Number || value instanceof Boolean
      ? Optional.of(value.toString())
      : Optional.empty();
  }
}
