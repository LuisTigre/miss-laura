package com.tigtech.misslaura.shared.infrastructure.security;

import org.junit.jupiter.api.Test;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class SecurityConfigTest {

    @Test
    void mapsSupabaseRoleAndOwnerRoleFromAppMetadata() {
        Jwt jwt = Jwt.withTokenValue("t").header("alg", "ES256")
                .claim("role", "authenticated")
                .claim("app_metadata", Map.of("role", "owner"))
                .build();

        assertThat(SecurityConfig.authorities(jwt)).extracting(GrantedAuthority::getAuthority)
                .containsExactly("ROLE_AUTHENTICATED", "ROLE_OWNER");
    }

    @Test
    void anonymousTokenWithoutRoleGetsNoAuthorities() {
        Jwt jwt = Jwt.withTokenValue("t").header("alg", "ES256").subject("x").build();

        assertThat(SecurityConfig.authorities(jwt)).isEmpty();
    }
}
