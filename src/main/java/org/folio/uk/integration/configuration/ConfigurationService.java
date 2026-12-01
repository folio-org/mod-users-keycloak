package org.folio.uk.integration.configuration;

import static org.folio.common.utils.CollectionUtils.toStream;

import java.util.List;
import lombok.RequiredArgsConstructor;
import org.folio.uk.integration.configuration.model.Config;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class ConfigurationService {
  private static final int MAX_ENTRIES = 1000;

  private final ConfigurationClient configurationClient;

  public List<Config> getEntries(String moduleName) {
    return toStream(configurationClient.queryEntries("module==" + moduleName, MAX_ENTRIES).getConfigs()).toList();
  }
}
