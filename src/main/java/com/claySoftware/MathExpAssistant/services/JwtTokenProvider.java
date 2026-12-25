package com.claySoftware.MathExpAssistant.services;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.stereotype.Service;

import com.claySoftware.MathExpAssistant.entities.UserEntity;
import com.claySoftware.MathExpAssistant.utils.AdminBypass;

import java.util.Date;
import java.util.Map;

@Service
public class JwtTokenProvider {

    @Value("${jwt.secret}")
    private String jwtSecret;

    @Value("${jwt.expiration}")
    private long jwtExpiration;

    private final AdminBypass adminBypass;
    private final UserService userService;

    public JwtTokenProvider(AdminBypass adminBypass, UserService userService) {
        this.adminBypass = adminBypass;
        this.userService = userService;
    }

    static String displayName(OidcUser user) {
        String name = user.getFullName();
        if (name == null || name.isBlank() || name.strip().equals(user.getSubject())) {
            name = (java.util.Objects.toString(user.getGivenName(), "").strip() + " "
                    + java.util.Objects.toString(user.getFamilyName(), "").strip()).strip();
        }
        return name.isBlank() || name.equals(user.getSubject()) ? "User" : name.strip();
    }

    public String createToken(Authentication authentication) {
        String sub;
        String username;
        String email;
        String pictureUrl;
        if (authentication.getPrincipal() instanceof OidcUser) {
            OidcUser oidcUser = (OidcUser) authentication.getPrincipal();
            sub = oidcUser.getSubject();
            username = displayName(oidcUser);
            email = oidcUser.getEmail();
            Map<String, Object> claims = oidcUser.getClaims();
            pictureUrl = claims.get("picture") != null ? claims.get("picture").toString() : null;
        } else {
            throw new IllegalArgumentException(
                    "Unexpected principal type: " + authentication.getPrincipal().getClass());
        }
        String role = adminBypass.isAdminEmail(email) ? "ADMIN" : "USER";

        UserEntity user = userService.upsertOAuthUser(sub, email, username, pictureUrl, role);

        return Jwts.builder()
                .setSubject(email)
                .claim("name", username)
                .claim("email", email)
                .claim("plan", userService.effectivePlan(user).name())
                .claim("role", role)
                .setIssuedAt(new Date())
                .setExpiration(new Date((new Date()).getTime() + jwtExpiration))
                .signWith(SignatureAlgorithm.HS512, jwtSecret)
                .compact();
    }

    public String getJwtSecret() {
        return jwtSecret;
    }
}
