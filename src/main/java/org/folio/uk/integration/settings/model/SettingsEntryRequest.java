package org.folio.uk.integration.settings.model;

import java.util.UUID;

public record SettingsEntryRequest(UUID id, String scope, String key, String value) {
}
