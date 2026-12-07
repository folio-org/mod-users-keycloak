package org.folio.uk.integration.configuration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import java.util.Arrays;
import java.util.UUID;
import org.folio.test.types.UnitTest;
import org.folio.uk.integration.configuration.model.Config;
import org.folio.uk.integration.configuration.model.Configurations;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@UnitTest
@ExtendWith(MockitoExtension.class)
class ConfigurationServiceTest {

  private static final String MODULE_NAME = "TESTMODULE";

  @InjectMocks private ConfigurationService configurationService;
  @Mock private ConfigurationClient configurationClient;

  @Test
  void getEntries_positive_returnsAllConfigsIncludingDisabled() {
    var enabled = config("A", "1");
    var disabled = config("B", "2").withEnabled(false);
    when(configurationClient.queryEntries("module==" + MODULE_NAME, 1000))
      .thenReturn(configurations(enabled, disabled));

    assertThat(configurationService.getEntries(MODULE_NAME)).containsExactly(enabled, disabled);
  }

  private static Configurations configurations(Config... configs) {
    return new Configurations().withConfigs(Arrays.asList(configs)).withTotalRecords(configs.length);
  }

  private static Config config(String code, String value) {
    return new Config()
      .withCode(code)
      .withEnabled(true)
      .withId(UUID.randomUUID().toString())
      .withConfigName("validation_rules")
      .withValue(value);
  }
}
