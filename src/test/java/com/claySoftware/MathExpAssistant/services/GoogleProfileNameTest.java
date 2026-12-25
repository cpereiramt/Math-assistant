package com.claySoftware.MathExpAssistant.services;

import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

class GoogleProfileNameTest {
    @Test
    void prefersProfileClaimsAndNeverUsesSubjectOrEmailAsFallback() {
        OidcUser user = mock(OidcUser.class);
        when(user.getSubject()).thenReturn("123456789123456789");
        when(user.getFullName()).thenReturn("  Ana Silva  ", null, "123456789123456789");
        assertEquals("Ana Silva", JwtTokenProvider.displayName(user));
        when(user.getGivenName()).thenReturn("Ana", null);
        when(user.getFamilyName()).thenReturn("Silva", null);
        assertEquals("Ana Silva", JwtTokenProvider.displayName(user));
        assertEquals("User", JwtTokenProvider.displayName(user));
    }
}
