package org.folio.uk.service;

import static java.nio.charset.StandardCharsets.UTF_8;
import static java.util.Collections.emptyList;
import static java.util.List.of;
import static java.util.UUID.randomUUID;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.folio.uk.domain.dto.IncludedField.EXPANDED_PERMS;
import static org.folio.uk.service.UserService.PERMISSION_NAME_FIELD;
import static org.folio.uk.utils.UserUtils.ORIGINAL_TENANT_ID_CUSTOM_FIELD;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.boot.test.context.SpringBootTest.WebEnvironment.NONE;

import jakarta.persistence.EntityNotFoundException;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.folio.spring.FolioExecutionContext;
import org.folio.spring.FolioModuleMetadata;
import org.folio.test.types.UnitTest;
import org.folio.uk.domain.dto.User;
import org.folio.uk.domain.dto.Users;
import org.folio.uk.exception.RequestValidationException;
import org.folio.uk.integration.inventory.ServicePointsClient;
import org.folio.uk.integration.inventory.ServicePointsUserClient;
import org.folio.uk.integration.inventory.model.ServicePointUserCollection;
import org.folio.uk.integration.keycloak.KeycloakException;
import org.folio.uk.integration.keycloak.KeycloakService;
import org.folio.uk.integration.keycloak.config.KeycloakFederatedAuthProperties;
import org.folio.uk.integration.policy.PolicyService;
import org.folio.uk.integration.roles.RolesKeycloakConfigurationProperties;
import org.folio.uk.integration.roles.UserCapabilitiesClient;
import org.folio.uk.integration.roles.UserCapabilitySetClient;
import org.folio.uk.integration.roles.UserPermissionsClient;
import org.folio.uk.integration.roles.UserRolesClient;
import org.folio.uk.integration.roles.model.CollectionResponse;
import org.folio.uk.integration.roles.model.UserPermissions;
import org.folio.uk.integration.users.UsersClient;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;

@UnitTest
@SpringBootTest(classes = {UserService.class, RetryTestConfiguration.class}, webEnvironment = NONE)
class UserServiceTest {

  private static final String PASSWORD = "dGVzdC1wYXNzd29yZA==";
  private static final String USERNAME = "test-username";

  @Autowired private UserService userService;
  @MockitoBean private UsersClient usersClient;
  @MockitoBean private ServicePointsUserClient servicePointsUserClient;
  @MockitoBean private ServicePointsClient servicePointsClient;
  @MockitoBean private KeycloakService keycloakService;
  @MockitoBean private UserPermissionsClient userPermissionsClient;
  @MockitoBean private UserRolesClient userRolesClient;
  @MockitoBean private UserCapabilitySetClient userCapabilitySetClient;
  @MockitoBean private UserCapabilitiesClient userCapabilitiesClient;
  @MockitoBean private PolicyService policyService;
  @MockitoBean private RolesKeycloakConfigurationProperties rolesKeycloakConfiguration;
  @MockitoBean private FolioModuleMetadata folioModuleMetadata;
  @MockitoBean private FolioExecutionContext folioExecutionContext;
  @MockitoBean private KeycloakFederatedAuthProperties keycloakFederatedAuthProperties;
  @MockitoBean private CapabilitiesService capabilitiesService;

  @AfterEach
  void tearDown() {
    verifyNoMoreInteractions(usersClient, keycloakService, userPermissionsClient, servicePointsUserClient,
      servicePointsClient);
  }

  @Test
  void createUserSafe_positive() {
    var user = user();
    when(usersClient.createUser(user)).thenReturn(user);

    var result = userService.createUserSafe(user, PASSWORD, false);

    assertThat(result).isEqualTo(user);
    verify(usersClient).createUser(user);
    verify(keycloakService).findUserByUsername(USERNAME, false);
    verify(keycloakService).upsertUser(user, PASSWORD);
  }

  @Test
  void createUserSafe_positive_userAlreadyExistsInModUsers() {
    var user = user("te*st");
    var users = new Users().addUsersItem(user).totalRecords(1);

    when(usersClient.createUser(user)).thenThrow(unprocessableContent());
    when(usersClient.query("username==\"te\\*st\"", 1)).thenReturn(users);

    var result = userService.createUserSafe(user, PASSWORD, false);

    assertThat(result).isEqualTo(user);
    verify(usersClient).createUser(user);
    verify(usersClient).query("username==\"te\\*st\"", 1);
    verify(keycloakService).findUserByUsername("te*st", false);
    verify(keycloakService).upsertUser(user, PASSWORD);
  }

  @Test
  void createUserSafe_positive_userAlreadyExistsInKeycloak() {
    var user = user();
    var users = new Users().addUsersItem(user).totalRecords(1);

    var keycloakException = new KeycloakException("Failed to create keycloak user", conflict());

    when(usersClient.createUser(user)).thenReturn(user);
    doThrow(keycloakException).when(keycloakService).upsertUser(user, PASSWORD);
    when(usersClient.query("username==\"test-username\"", 1)).thenReturn(users);

    var result = userService.createUserSafe(user, PASSWORD, false);

    assertThat(result).isEqualTo(user);
    verify(usersClient).createUser(user);
    verify(keycloakService).findUserByUsername(USERNAME, false);
    verify(keycloakService).upsertUser(user, PASSWORD);
  }

  @Test
  void createUserSafe_negative_userAlreadyExistsInModUsersButNotFoundByUsername() {
    var user = user();
    var foundUsers = new Users().users(emptyList()).totalRecords(0);

    when(usersClient.createUser(user)).thenThrow(unprocessableContent());
    when(usersClient.query("username==\"test-username\"", 1)).thenReturn(foundUsers);

    assertThatThrownBy(() -> userService.createUserSafe(user, PASSWORD, false))
      .isInstanceOf(EntityNotFoundException.class)
      .hasMessage("Failed to find user: service = mod-users, username = test-username");

    verify(usersClient).createUser(user);
    verify(usersClient).query("username==\"test-username\"", 1);
    verify(keycloakService).findUserByUsername(USERNAME, false);
  }

  @Test
  void createUserSafe_positive_retryInvokedForModUsersCall() {
    var user = user();
    var error = internalServerError();
    when(usersClient.createUser(user)).thenThrow(error).thenReturn(user);

    var result = userService.createUserSafe(user, PASSWORD, false);

    assertThat(result).isEqualTo(user);
    verify(usersClient, times(2)).createUser(user);
    verify(keycloakService, times(2)).findUserByUsername(USERNAME, false);
    verify(keycloakService).upsertUser(user, PASSWORD);
  }

  @Test
  void createUserSafe_positive_retryInvokedForKeycloakCall() {
    var user = user();
    var keycloakException = new KeycloakException("Failed to create keycloak user", serviceUnavailable());

    when(usersClient.createUser(user)).thenReturn(user);
    doThrow(keycloakException).doThrow(keycloakException).doReturn(UUID.randomUUID().toString())
      .when(keycloakService).upsertUser(user, PASSWORD);

    var result = userService.createUserSafe(user, PASSWORD, false);

    assertThat(result).isEqualTo(user);
    verify(usersClient, times(3)).createUser(user);
    verify(keycloakService, times(3)).findUserByUsername(USERNAME, false);
    verify(keycloakService, times(3)).upsertUser(user, PASSWORD);
  }

  @Test
  void deleteUser_positive_userExists_withResources() {
    var user = user();
    var userId = user.getId();
    var collectionResponse = new CollectionResponse();
    collectionResponse.setTotalRecords(1);

    when(usersClient.lookupUserById(userId)).thenReturn(Optional.of(user));
    doNothing().when(keycloakService).deleteUser(userId);
    doNothing().when(usersClient).deleteUser(userId);
    doNothing().when(userRolesClient).deleteUserRoles(userId);
    doNothing().when(userCapabilitySetClient).deleteUserCapabilitySet(userId);
    doNothing().when(userCapabilitiesClient).deleteUserCapabilities(userId);
    doNothing().when(policyService).removePolicyByUserId(userId);
    when(userRolesClient.findUserRoles(userId)).thenReturn(Optional.of(collectionResponse));
    when(userCapabilitySetClient.findUserCapabilitySet(userId)).thenReturn(Optional.of(collectionResponse));
    when(userCapabilitiesClient.findUserCapabilities(userId)).thenReturn(Optional.of(collectionResponse));

    userService.deleteUser(userId);

    verify(usersClient).lookupUserById(userId);
    verify(usersClient).deleteUser(userId);
    verify(keycloakService).deleteUser(userId);
    verify(capabilitiesService).unassignAll(userId);
  }

  @Test
  void deleteUser_positive_userExists_withoutResources() {
    var user = user();
    var userId = user.getId();
    var collectionResponse = new CollectionResponse();
    collectionResponse.setTotalRecords(0);

    when(usersClient.lookupUserById(userId)).thenReturn(Optional.of(user));
    doNothing().when(keycloakService).deleteUser(userId);
    doNothing().when(usersClient).deleteUser(userId);
    doNothing().when(userRolesClient).deleteUserRoles(userId);
    doNothing().when(userCapabilitySetClient).deleteUserCapabilitySet(userId);
    doNothing().when(userCapabilitiesClient).deleteUserCapabilities(userId);
    doNothing().when(policyService).removePolicyByUserId(userId);
    when(userRolesClient.findUserRoles(userId)).thenReturn(Optional.of(collectionResponse));
    when(userCapabilitySetClient.findUserCapabilitySet(userId)).thenReturn(Optional.of(collectionResponse));
    when(userCapabilitiesClient.findUserCapabilities(userId)).thenReturn(Optional.of(collectionResponse));

    userService.deleteUser(userId);

    verify(usersClient).lookupUserById(userId);
    verify(usersClient).deleteUser(userId);
    verify(keycloakService).deleteUser(userId);
    verify(userRolesClient, times(0)).deleteUserRoles(userId);
    verify(userCapabilitySetClient, times(0)).deleteUserCapabilitySet(userId);
    verify(userCapabilitiesClient, times(0)).deleteUserCapabilities(userId);
    verify(capabilitiesService).unassignAll(userId);
  }

  @Test
  void deleteUser_positive_userNotExists() {
    var user = user();
    var userId = user.getId();

    when(usersClient.lookupUserById(userId)).thenReturn(Optional.empty());
    doNothing().when(keycloakService).deleteUser(userId);

    userService.deleteUser(userId);

    verify(usersClient).lookupUserById(userId);
    verify(usersClient, times(0)).deleteUser(userId);
    verify(keycloakService).deleteUser(userId);
  }

  @Test
  void deleteUserById_positive_withResources() {
    var userId = randomUUID();
    var collectionResponse = new CollectionResponse();
    collectionResponse.setTotalRecords(1);

    doNothing().when(keycloakService).deleteUser(userId);
    doNothing().when(usersClient).deleteUser(userId);
    doNothing().when(userRolesClient).deleteUserRoles(userId);
    doNothing().when(userCapabilitySetClient).deleteUserCapabilitySet(userId);
    doNothing().when(userCapabilitiesClient).deleteUserCapabilities(userId);
    doNothing().when(policyService).removePolicyByUserId(userId);
    when(userRolesClient.findUserRoles(userId)).thenReturn(Optional.of(collectionResponse));
    when(userCapabilitySetClient.findUserCapabilitySet(userId)).thenReturn(Optional.of(collectionResponse));
    when(userCapabilitiesClient.findUserCapabilities(userId)).thenReturn(Optional.of(collectionResponse));

    userService.deleteUserById(userId);

    verify(usersClient).deleteUser(userId);
    verify(keycloakService).deleteUser(userId);
    verify(capabilitiesService).unassignAll(userId);
  }

  @Test
  void resolvePermissions() {
    var userId = randomUUID();
    var request = of("user.item.*");
    var response = of("user.item.get", "user.item.post", "user.item.put");
    var userPermissions = new UserPermissions();
    userPermissions.setPermissions(response);

    when(userPermissionsClient.getPermissionsForUser(userId, false, request, null)).thenReturn(userPermissions);

    var result = userService.resolvePermissions(userId, request);

    assertThat(result).containsExactlyInAnyOrderElementsOf(response);
    verify(userPermissionsClient).getPermissionsForUser(userId, false, request, null);
  }

  @Test
  void getUserBySelfReference_positive() {
    var userId = randomUUID();
    when(rolesKeycloakConfiguration.isIncludeOnlyVisiblePermissions()).thenReturn(true);
    when(folioExecutionContext.getToken()).thenReturn(jwt(userId));
    when(usersClient.lookupUserById(userId)).thenReturn(Optional.of(mock(User.class)));
    when(servicePointsUserClient.getServicePointsUser(userId)).thenReturn(mock(ServicePointUserCollection.class));
    var permissions = new UserPermissions();
    permissions.setPermissions(List.of("some.permission"));
    when(userPermissionsClient.getPermissionsForUser(eq(userId), any(), any(), any())).thenReturn(permissions);

    var resultExpanded = userService.getUserBySelfReference(List.of(EXPANDED_PERMS), true, false);

    verify(usersClient, times(1)).lookupUserById(userId);
    verify(userPermissionsClient, times(1)).getPermissionsForUser(userId, true, null, true);
    verify(servicePointsUserClient, times(1)).getServicePointsUser(userId);

    assertThat(resultExpanded.getPermissions()).isNotNull();
    assertThat(resultExpanded.getPermissions().getPermissions()).hasSize(1);
    assertThat(resultExpanded.getPermissions().getPermissions().get(0)).isEqualTo(
      Map.of(PERMISSION_NAME_FIELD, "some.permission"));

    var result = userService.getUserBySelfReference(List.of(EXPANDED_PERMS), false, false);

    verify(usersClient, times(2)).lookupUserById(userId);
    verify(userPermissionsClient, times(2)).getPermissionsForUser(userId, true, null, true);
    verify(servicePointsUserClient, times(2)).getServicePointsUser(userId);

    assertThat(result.getPermissions()).isNotNull();
    assertThat(result.getPermissions().getPermissions()).hasSize(1);
    assertThat(result.getPermissions().getPermissions().get(0)).isEqualTo("some.permission");
  }

  @Test
  void getUserBySelfReference_positive_overrideUser() {
    var userId = randomUUID();
    var user = mock(User.class);
    when(user.getId()).thenReturn(userId);
    when(user.getUsername()).thenReturn("username-12345");
    when(user.getType()).thenReturn("shadow");
    when(user.getCustomFields().get(ORIGINAL_TENANT_ID_CUSTOM_FIELD))
      .thenReturn(Map.of(ORIGINAL_TENANT_ID_CUSTOM_FIELD, "testtenant"));
    when(rolesKeycloakConfiguration.isIncludeOnlyVisiblePermissions()).thenReturn(true);
    when(folioExecutionContext.getToken()).thenReturn(jwt(userId));
    when(folioExecutionContext.getAllHeaders()).thenReturn(Map.ofEntries(
      Map.entry("x-okapi-tenant", List.of("centraltenant"))));
    when(usersClient.lookupUserById(userId)).thenReturn(Optional.of(user));
    when(servicePointsUserClient.getServicePointsUser(userId)).thenReturn(mock(ServicePointUserCollection.class));
    var permissions = new UserPermissions();
    permissions.setPermissions(List.of("some.permission"));
    when(userPermissionsClient.getPermissionsForUser(eq(userId), any(), any(), any())).thenReturn(permissions);

    var resultExpanded = userService.getUserBySelfReference(List.of(EXPANDED_PERMS), true, true);

    verify(usersClient, times(2)).lookupUserById(userId);
    verify(userPermissionsClient, times(1)).getPermissionsForUser(userId, true, null, true);
    verify(servicePointsUserClient, times(1)).getServicePointsUser(userId);

    assertThat(resultExpanded.getPermissions()).isNotNull();
    assertThat(resultExpanded.getPermissions().getPermissions()).hasSize(1);
    assertThat(resultExpanded.getPermissions().getPermissions().get(0)).isEqualTo(
      Map.of(PERMISSION_NAME_FIELD, "some.permission"));

    var result = userService.getUserBySelfReference(List.of(EXPANDED_PERMS), false, true);

    verify(usersClient, times(4)).lookupUserById(userId);
    verify(userPermissionsClient, times(2)).getPermissionsForUser(userId, true, null, true);
    verify(servicePointsUserClient, times(2)).getServicePointsUser(userId);

    assertThat(result.getPermissions()).isNotNull();
    assertThat(result.getPermissions().getPermissions()).hasSize(1);
    assertThat(result.getPermissions().getPermissions().get(0)).isEqualTo("some.permission");
  }

  @Test
  void getUserBySelfReference_positive_noCustomFieldOriginalTenantId() {
    var userId = randomUUID();
    var user = mock(User.class);
    when(user.getId()).thenReturn(userId);
    when(user.getUsername()).thenReturn("username_12345");
    when(user.getType()).thenReturn("shadow");
    // No custom Field "originaltenantid"
    when(user.getCustomFields().get(ORIGINAL_TENANT_ID_CUSTOM_FIELD))
      .thenReturn(Map.of());
    when(rolesKeycloakConfiguration.isIncludeOnlyVisiblePermissions()).thenReturn(true);
    when(folioExecutionContext.getToken()).thenReturn(jwt(userId));
    when(folioExecutionContext.getAllHeaders()).thenReturn(Map.ofEntries(
      Map.entry("x-okapi-tenant", List.of("centraltenant"))));
    when(usersClient.lookupUserById(userId)).thenReturn(Optional.of(user));
    when(servicePointsUserClient.getServicePointsUser(userId)).thenReturn(mock(ServicePointUserCollection.class));
    var permissions = new UserPermissions();
    permissions.setPermissions(List.of("some.permission"));
    when(userPermissionsClient.getPermissionsForUser(eq(userId), any(), any(), any())).thenReturn(permissions);

    var resultExpanded = userService.getUserBySelfReference(List.of(EXPANDED_PERMS), true, true);

    verify(usersClient, times(1)).lookupUserById(userId);
    verify(userPermissionsClient, times(1)).getPermissionsForUser(userId, true, null, true);
    verify(servicePointsUserClient, times(1)).getServicePointsUser(userId);

    assertThat(resultExpanded.getPermissions()).isNotNull();
    assertThat(resultExpanded.getPermissions().getPermissions()).hasSize(1);
    assertThat(resultExpanded.getPermissions().getPermissions().get(0)).isEqualTo(
      Map.of(PERMISSION_NAME_FIELD, "some.permission"));
  }

  @Test
  void updateUserOnEvent_positive_deactivateUser() {
    var userId = randomUUID();
    var newValue = new User().id(userId).active(false);
    var oldValue = new User().id(userId).active(true);

    userService.updateUserOnEvent(newValue, oldValue);

    verify(keycloakService).disableUser(userId);
  }

  @Test
  void updateUserOnEvent_positive_activateUser() {
    var userId = randomUUID();
    var newValue = new User().id(userId).active(true);
    var oldValue = new User().id(userId).active(false);

    userService.updateUserOnEvent(newValue, oldValue);

    verify(keycloakService).enableUser(userId);
  }

  @Test
  void updateUserOnEvent_positive_noActiveStatusChange() {
    var userId = randomUUID();
    var newValue = new User().id(userId).active(true);
    var oldValue = new User().id(userId).active(true);

    userService.updateUserOnEvent(newValue, oldValue);

    verifyNoInteractions(keycloakService);
  }

  @Test
  void updateUserOnEvent_negative_nullNewValue() {
    var oldValue = new User().id(randomUUID()).active(true);

    assertThatThrownBy(() -> userService.updateUserOnEvent(null, oldValue))
      .isInstanceOf(NullPointerException.class)
      .hasMessage("New user value must not be null");
  }

  @Test
  void updateUserOnEvent_negative_nullOldValue() {
    var newValue = new User().id(randomUUID()).active(false);

    assertThatThrownBy(() -> userService.updateUserOnEvent(newValue, null))
      .isInstanceOf(NullPointerException.class)
      .hasMessage("Old user value must not be null");
  }

  @ParameterizedTest
  @ValueSource(strings = {"staff", ""})
  void getUserBySelfReference_positive_overrideUserWrongUserType(String userType) {
    var userId = randomUUID();
    var user = mock(User.class);
    when(user.getId()).thenReturn(userId);
    when(user.getUsername()).thenReturn("username-12345");
    // Wrong user type (expecting "shadow")
    when(user.getType()).thenReturn(userType);
    when(user.getCustomFields().get(ORIGINAL_TENANT_ID_CUSTOM_FIELD))
      .thenReturn(Map.of(ORIGINAL_TENANT_ID_CUSTOM_FIELD, "testtenant"));
    when(rolesKeycloakConfiguration.isIncludeOnlyVisiblePermissions()).thenReturn(true);
    when(folioExecutionContext.getToken()).thenReturn(jwt(userId));
    when(folioExecutionContext.getAllHeaders()).thenReturn(Map.ofEntries(
      Map.entry("x-okapi-tenant", List.of("centraltenant"))));
    when(usersClient.lookupUserById(userId)).thenReturn(Optional.of(user));
    when(servicePointsUserClient.getServicePointsUser(userId)).thenReturn(mock(ServicePointUserCollection.class));
    var permissions = new UserPermissions();
    permissions.setPermissions(List.of("some.permission"));
    when(userPermissionsClient.getPermissionsForUser(eq(userId), any(), any(), any())).thenReturn(permissions);

    var resultExpanded = userService.getUserBySelfReference(List.of(EXPANDED_PERMS), true, true);

    verify(usersClient, times(1)).lookupUserById(userId);
    verify(userPermissionsClient, times(1)).getPermissionsForUser(userId, true, null, true);
    verify(servicePointsUserClient, times(1)).getServicePointsUser(userId);

    assertThat(resultExpanded.getPermissions()).isNotNull();
    assertThat(resultExpanded.getPermissions().getPermissions()).hasSize(1);
    assertThat(resultExpanded.getPermissions().getPermissions().get(0)).isEqualTo(
      Map.of(PERMISSION_NAME_FIELD, "some.permission"));
  }

  @Test
  void getUserBySelfReference_positive_spoofedHeaderIgnored() {
    var tokenUserId = randomUUID();
    var headerUserId = randomUUID();
    when(rolesKeycloakConfiguration.isIncludeOnlyVisiblePermissions()).thenReturn(true);
    lenient().when(folioExecutionContext.getUserId()).thenReturn(headerUserId);
    when(folioExecutionContext.getToken()).thenReturn(jwt(tokenUserId));
    when(usersClient.lookupUserById(tokenUserId)).thenReturn(Optional.of(mock(User.class)));
    var servicePointsUser = mock(ServicePointUserCollection.class);
    when(servicePointsUserClient.getServicePointsUser(tokenUserId)).thenReturn(servicePointsUser);
    var permissions = new UserPermissions();
    permissions.setPermissions(List.of("some.permission"));
    when(userPermissionsClient.getPermissionsForUser(eq(tokenUserId), any(), any(), any())).thenReturn(permissions);

    var result = userService.getUserBySelfReference(List.of(EXPANDED_PERMS), false, false);

    assertThat(result.getPermissions().getUserId()).isEqualTo(tokenUserId.toString());
    verify(usersClient).lookupUserById(tokenUserId);
    verify(userPermissionsClient).getPermissionsForUser(tokenUserId, true, null, true);
    verify(servicePointsUserClient).getServicePointsUser(tokenUserId);
    verify(usersClient, never()).lookupUserById(headerUserId);
  }

  @Test
  void getUserBySelfReference_positive_spoofedHeaderIgnored_overrideUserShadow() {
    var tokenUserId = randomUUID();
    var headerUserId = randomUUID();
    var user = mock(User.class);
    when(user.getId()).thenReturn(tokenUserId);
    when(user.getUsername()).thenReturn("username-12345");
    when(user.getType()).thenReturn("shadow");
    when(user.getCustomFields().get(ORIGINAL_TENANT_ID_CUSTOM_FIELD))
      .thenReturn(Map.of(ORIGINAL_TENANT_ID_CUSTOM_FIELD, "testtenant"));
    when(rolesKeycloakConfiguration.isIncludeOnlyVisiblePermissions()).thenReturn(true);
    lenient().when(folioExecutionContext.getUserId()).thenReturn(headerUserId);
    when(folioExecutionContext.getToken()).thenReturn(jwt(tokenUserId));
    when(folioExecutionContext.getAllHeaders()).thenReturn(Map.ofEntries(
      Map.entry("x-okapi-tenant", List.of("centraltenant"))));
    when(usersClient.lookupUserById(tokenUserId)).thenReturn(Optional.of(user));
    var servicePointsUser = mock(ServicePointUserCollection.class);
    when(servicePointsUserClient.getServicePointsUser(tokenUserId)).thenReturn(servicePointsUser);
    var permissions = new UserPermissions();
    permissions.setPermissions(List.of("some.permission"));
    when(userPermissionsClient.getPermissionsForUser(eq(tokenUserId), any(), any(), any())).thenReturn(permissions);

    userService.getUserBySelfReference(List.of(EXPANDED_PERMS), true, true);

    verify(usersClient, times(2)).lookupUserById(tokenUserId);
    verify(userPermissionsClient).getPermissionsForUser(tokenUserId, true, null, true);
    verify(servicePointsUserClient).getServicePointsUser(tokenUserId);
    verify(usersClient, never()).lookupUserById(headerUserId);
  }

  @Test
  void getUserBySelfReference_positive_headerAbsent() {
    var tokenUserId = randomUUID();
    when(rolesKeycloakConfiguration.isIncludeOnlyVisiblePermissions()).thenReturn(true);
    lenient().when(folioExecutionContext.getUserId()).thenReturn(null);
    when(folioExecutionContext.getToken()).thenReturn(jwt(tokenUserId));
    when(usersClient.lookupUserById(tokenUserId)).thenReturn(Optional.of(mock(User.class)));
    var servicePointsUser = mock(ServicePointUserCollection.class);
    when(servicePointsUserClient.getServicePointsUser(tokenUserId)).thenReturn(servicePointsUser);
    var permissions = new UserPermissions();
    permissions.setPermissions(List.of("some.permission"));
    when(userPermissionsClient.getPermissionsForUser(eq(tokenUserId), any(), any(), any())).thenReturn(permissions);

    var result = userService.getUserBySelfReference(List.of(EXPANDED_PERMS), false, false);

    assertThat(result.getPermissions().getUserId()).isEqualTo(tokenUserId.toString());
    verify(usersClient).lookupUserById(tokenUserId);
    verify(userPermissionsClient).getPermissionsForUser(tokenUserId, true, null, true);
    verify(servicePointsUserClient).getServicePointsUser(tokenUserId);
  }

  @ParameterizedTest
  @NullSource
  @ValueSource(strings = {"", "   ", "only.two", "a.!!!not-base64!!!.c", "a.bm90LWpzb24.c",
    "a.e30.c", "a.eyJ1c2VyX2lkIjoibm90LWEtdXVpZCJ9.c"})
  void getUserBySelfReference_negative_unusableToken(String token) {
    lenient().when(folioExecutionContext.getUserId()).thenReturn(randomUUID());
    when(folioExecutionContext.getToken()).thenReturn(token);
    var expandedPerms = List.of(EXPANDED_PERMS);

    assertThatThrownBy(() -> userService.getUserBySelfReference(expandedPerms, false, false))
      .isInstanceOf(RequestValidationException.class)
      .hasMessage("User id was not found in token");
  }

  @Test
  void getUserBySelfReference_negative_unknownUser() {
    var userId = randomUUID();
    when(folioExecutionContext.getToken()).thenReturn(jwt(userId));
    when(usersClient.lookupUserById(userId)).thenReturn(Optional.empty());
    var expandedPerms = List.of(EXPANDED_PERMS);

    assertThatThrownBy(() -> userService.getUserBySelfReference(expandedPerms, false, false))
      .isInstanceOf(EntityNotFoundException.class);
    verify(usersClient).lookupUserById(userId);
  }

  private static String jwt(UUID userId) {
    var payload = Base64.getUrlEncoder().withoutPadding()
      .encodeToString(("{\"user_id\":\"" + userId + "\"}").getBytes(UTF_8));
    return "eyJhbGciOiJub25lIn0." + payload + ".signature";
  }

  private static User user() {
    return user(USERNAME);
  }

  private static User user(String username) {
    return new User()
      .id(randomUUID())
      .username(username);
  }

  private static HttpClientErrorException.Conflict conflict() {
    return (HttpClientErrorException.Conflict) HttpClientErrorException.create(HttpStatus.CONFLICT,
      "Conflict", HttpHeaders.EMPTY, null, UTF_8);
  }

  private static HttpServerErrorException.InternalServerError internalServerError() {
    return (HttpServerErrorException.InternalServerError) HttpServerErrorException.create(
      HttpStatus.INTERNAL_SERVER_ERROR, "Internal Server Error", HttpHeaders.EMPTY, null, UTF_8);
  }

  private static HttpServerErrorException.ServiceUnavailable serviceUnavailable() {
    return (HttpServerErrorException.ServiceUnavailable) HttpServerErrorException.create(
      HttpStatus.SERVICE_UNAVAILABLE, "Service Unavailable", HttpHeaders.EMPTY, null, UTF_8);
  }

  private static HttpClientErrorException unprocessableContent() {
    return HttpClientErrorException.create(
      HttpStatus.UNPROCESSABLE_CONTENT, "Unprocessable Content", HttpHeaders.EMPTY, null, UTF_8);
  }
}
