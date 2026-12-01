package org.folio.uk.integration.configuration;

import org.folio.uk.integration.configuration.model.Configurations;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;

/**
 * Client for mod-configuration module. Used only to read legacy entries during tenant initialization.
 */
@HttpExchange(url = "configurations")
public interface ConfigurationClient {

  @GetExchange("entries")
  Configurations queryEntries(@RequestParam("query") String query,
    @RequestParam(value = "limit", required = false) Integer limit);
}
