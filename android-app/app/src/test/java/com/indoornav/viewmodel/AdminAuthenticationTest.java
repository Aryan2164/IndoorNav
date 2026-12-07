package com.indoornav.viewmodel;

import org.junit.Test;
import java.util.List;
import java.util.Map;

import static org.junit.Assert.*;

public class AdminAuthenticationTest {
    @Test public void usesOnlyRolesFromAnAuthenticatedServerResponse() {
        assertEquals(List.of("ROLE_ADMIN", "ROLE_SURVEYOR"), AdminViewModel.authenticatedRoles(
                Map.of("authenticated", true, "username", "admin", "roles", List.of("ROLE_ADMIN", "ROLE_SURVEYOR"))));
        assertEquals(List.of("ROLE_USER"), AdminViewModel.authenticatedRoles(
                Map.of("authenticated", true, "username", "user", "roles", List.of("ROLE_USER"))));
        assertTrue(AdminViewModel.authenticatedRoles(Map.of("authenticated", false, "username", "admin",
                "roles", List.of("ROLE_ADMIN"))).isEmpty());
        assertTrue(AdminViewModel.authenticatedRoles(Map.of("authenticated", true, "roles", List.of("ROLE_ADMIN"))).isEmpty());
        assertTrue(AdminViewModel.authenticatedRoles(Map.of("authenticated", true, "username", "admin",
                "roles", List.of(1))).isEmpty());
    }

    @Test public void distinguishesCredentialsAuthorizationAndServerErrors() {
        assertEquals("Incorrect username or password.", AdminViewModel.signInHttpError(401));
        assertTrue(AdminViewModel.signInHttpError(403).contains("not allowed"));
        assertTrue(AdminViewModel.signInHttpError(503).contains("server error"));
        assertTrue(AdminViewModel.signInHttpError(404).contains("server URL"));
    }
}
