package org.folio.uk.service;

import java.util.Arrays;
import java.util.List;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Password reset settings. Each constant name is the legacy mod-configuration code; the key is the mod-settings key.
 */
@Getter
@RequiredArgsConstructor
public enum PasswordResetSetting {

  RESET_PASSWORD_UI_PATH("resetPasswordPath"),
  FORGOT_PASSWORD_UI_PATH("forgotPasswordPath"),
  RESET_PASSWORD_LINK_EXPIRATION_TIME("resetPasswordLinkExpirationTime"),
  RESET_PASSWORD_LINK_EXPIRATION_UNIT_OF_TIME("resetPasswordLinkExpirationUnitOfTime"),
  PUT_RESET_TOKEN_IN_QUERY_PARAMS("putResetTokenInQueryParams");

  public static final String SCOPE = "mod-users-keycloak.config.manage";

  private final String key;

  public static List<PasswordResetSetting> all() {
    return Arrays.asList(values());
  }
}
