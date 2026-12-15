package org.folio.uk.integration.settings;

import org.folio.uk.integration.settings.model.BaseUrlResponse;
import org.folio.uk.integration.settings.model.SettingsEntries;
import org.folio.uk.integration.settings.model.SettingsEntryRequest;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;
import org.springframework.web.service.annotation.PostExchange;

@HttpExchange
public interface SettingsClient {

  @GetExchange("base-url")
  BaseUrlResponse getBaseUrl();

  @GetExchange("settings/entries")
  SettingsEntries getEntries(@RequestParam("query") String query, @RequestParam("limit") int limit);

  @PostExchange("settings/entries")
  void createEntry(@RequestBody SettingsEntryRequest request);
}
