package org.folio.uk.integration.settings;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.folio.test.types.UnitTest;
import org.folio.uk.integration.settings.model.SettingsEntries;
import org.folio.uk.integration.settings.model.SettingsEntry;
import org.folio.uk.integration.settings.model.SettingsEntryRequest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@UnitTest
@ExtendWith(MockitoExtension.class)
class SettingsServiceTest {

  private static final String QUERY = "scope==mod-users-keycloak.config.manage and (key==a or key==b)";

  @InjectMocks private SettingsService settingsService;
  @Mock private SettingsClient settingsClient;

  @Test
  void getSettings_positive_returnsValuesSkippingNulls() {
    var entries = new SettingsEntries(List.of(new SettingsEntry("a", "1"), new SettingsEntry("b", null)));
    when(settingsClient.getEntries(QUERY, 2)).thenReturn(entries);

    var result = settingsService.getSettings(List.of("a", "b"));

    assertThat(result).isEqualTo(Map.of("a", "1"));
  }

  @Test
  void getSettings_positive_scalarValuesAreTextAndNonScalarIgnored() {
    var entries = new SettingsEntries(List.of(new SettingsEntry("a", 24), new SettingsEntry("b", true),
      new SettingsEntry("c", List.of("x")), new SettingsEntry("d", Map.of("k", "v"))));
    when(settingsClient.getEntries("scope==mod-users-keycloak.config.manage and (key==a or key==b or key==c or key==d)",
      4)).thenReturn(entries);

    var result = settingsService.getSettings(List.of("a", "b", "c", "d"));

    assertThat(result).isEqualTo(Map.of("a", "24", "b", "true"));
  }

  @Test
  void getSettings_positive_noItems() {
    when(settingsClient.getEntries(QUERY, 2)).thenReturn(new SettingsEntries(List.of()));

    assertThat(settingsService.getSettings(List.of("a", "b"))).isEmpty();
  }

  @Test
  void getSettings_positive_emptyKeys_doesNotCallClient() {
    assertThat(settingsService.getSettings(List.of())).isEmpty();
    verifyNoInteractions(settingsClient);
  }

  @Test
  void getSettings_positive_nullResponseOrItems_returnsEmpty() {
    when(settingsClient.getEntries(QUERY, 2)).thenReturn(null, new SettingsEntries(null));

    assertThat(settingsService.getSettings(List.of("a", "b"))).isEmpty();
    assertThat(settingsService.getSettings(List.of("a", "b"))).isEmpty();
  }

  @Test
  void getSettings_positive_skipsNullItemsAndNullKeys() {
    var items = new ArrayList<SettingsEntry>();
    items.add(null);
    items.add(new SettingsEntry(null, "x"));
    items.add(new SettingsEntry("a", "1"));
    when(settingsClient.getEntries(QUERY, 2)).thenReturn(new SettingsEntries(items));

    assertThat(settingsService.getSettings(List.of("a", "b"))).isEqualTo(Map.of("a", "1"));
  }

  @Test
  void getSettings_positive_duplicateKeys_lastWins() {
    var entries = new SettingsEntries(List.of(new SettingsEntry("a", "1"), new SettingsEntry("a", "2")));
    when(settingsClient.getEntries(QUERY, 2)).thenReturn(entries);

    assertThat(settingsService.getSettings(List.of("a", "b"))).isEqualTo(Map.of("a", "2"));
  }

  @Test
  void getExistingKeys_positive_emptyCandidates_doesNotCallClient() {
    assertThat(settingsService.getExistingKeys(List.of())).isEmpty();
    verifyNoInteractions(settingsClient);
  }

  @Test
  void getExistingKeys_returnsOnlyKeysPresent() {
    var entries = new SettingsEntries(List.of(new SettingsEntry("a", "1"), new SettingsEntry("b", null)));
    when(settingsClient.getEntries(QUERY, 2)).thenReturn(entries);

    var result = settingsService.getExistingKeys(List.of("a", "b"));

    assertThat(result).isEqualTo(Set.of("a", "b"));
  }

  @Test
  void getExistingKeys_noEntries_returnsEmpty() {
    when(settingsClient.getEntries(QUERY, 2)).thenReturn(new SettingsEntries(List.of()));

    assertThat(settingsService.getExistingKeys(List.of("a", "b"))).isEmpty();
  }

  @Test
  void createEntry_postsBodyWithScopeKeyValueAndUuid() {
    settingsService.createEntry("resetPasswordPath", "/rp");

    var captor = ArgumentCaptor.forClass(SettingsEntryRequest.class);
    verify(settingsClient).createEntry(captor.capture());
    var request = captor.getValue();
    assertThat(request.scope()).isEqualTo("mod-users-keycloak.config.manage");
    assertThat(request.key()).isEqualTo("resetPasswordPath");
    assertThat(request.value()).isEqualTo("/rp");
    assertThat(request.id()).isNotNull();
  }
}
