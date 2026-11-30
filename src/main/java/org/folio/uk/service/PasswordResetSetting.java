package org.folio.uk.service;

import java.util.Arrays;
import java.util.List;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum PasswordResetSetting {

  FOLIO_HOST("FOLIO_HOST", "resetPasswordHost"),
  RESET_PASSWORD_UI_PATH("RESET_PASSWORD_UI_PATH", "resetPasswordPath"),
  FORGOT_PASSWORD_UI_PATH("FORGOT_PASSWORD_UI_PATH", "forgotPasswordPath"),
  RESET_PASSWORD_LINK_EXPIRATION_TIME("RESET_PASSWORD_LINK_EXPIRATION_TIME", "resetPasswordLinkExpirationTime"),
  RESET_PASSWORD_LINK_EXPIRATION_UNIT_OF_TIME("RESET_PASSWORD_LINK_EXPIRATION_UNIT_OF_TIME",
    "resetPasswordLinkExpirationUnitOfTime"),
  PUT_RESET_TOKEN_IN_QUERY_PARAMS("PUT_RESET_TOKEN_IN_QUERY_PARAMS", "putResetTokenInQueryParams");

  public static final String SCOPE = "mod-users-bl";
  public static final String FORGOTTEN_USERNAME_FIELDS_KEY = "forgottenUsernameFields";
  public static final String FORGOTTEN_PASSWORD_FIELDS_KEY = "forgottenPasswordFields";

  private final String legacyCode;
  private final String key;

  public static List<PasswordResetSetting> all() {
    return Arrays.asList(values());
  }
}
