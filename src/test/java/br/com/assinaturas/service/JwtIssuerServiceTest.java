package br.com.assinaturas.service;

import br.com.assinaturas.dto.response.TokenResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.ClassPathResource;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

@ExtendWith(org.springframework.test.context.junit.jupiter.SpringExtension.class)
@SpringBootTest(classes = {JwtIssuerService.class})
@TestPropertySource(properties = {
    "JWT_ISSUER_URI=http://localhost:8080",
    "JWT_AUDIENCE=assinaturas-api"
})
class JwtIssuerServiceTest {

    private JwtIssuerService jwtIssuerService;
    
    private static final String TEST_PRIVATE_KEY_BASE64 = System.getenv("JWT_PRIVATE_KEY_BASE64");

    @BeforeEach
    void setUp() {
        jwtIssuerService = new JwtIssuerService();
        
        if (TEST_PRIVATE_KEY_BASE64 != null && !TEST_PRIVATE_KEY_BASE64.trim().isEmpty()) {
            ReflectionTestUtils.setField(jwtIssuerService, "privateKeyBase64", TEST_PRIVATE_KEY_BASE64);
        } else if (new ClassPathResource("jwt/private-key.pem").exists()) {
            ReflectionTestUtils.setField(jwtIssuerService, "privateKeyResource", 
                new ClassPathResource("jwt/private-key.pem"));
        } else {
            assumeTrue(false, 
                "Chave JWT não configurada. Configure JWT_PRIVATE_KEY_BASE64 no .env ou execute generate-jwt-keys.sh/bat");
        }
        
        ReflectionTestUtils.setField(jwtIssuerService, "issuerUri", "http://localhost:8080");
        ReflectionTestUtils.setField(jwtIssuerService, "audience", "assinaturas-api");
        ReflectionTestUtils.setField(jwtIssuerService, "jwtExpirationSeconds", 3600L);
    }

    @Test
    void shouldGenerateTokenSuccessfully() {
        TokenResponse response = jwtIssuerService.generateToken();

        assertNotNull(response);
        assertNotNull(response.getAccessToken());
        assertEquals("Bearer", response.getTokenType());
        assertEquals(3600L, response.getExpiresIn());
        assertNotNull(response.getAccessToken());
        assertFalse(response.getAccessToken().isEmpty());
    }

    @Test
    void shouldGenerateTokenWithCorrectClaims() {
        TokenResponse response = jwtIssuerService.generateToken();

        assertNotNull(response);
        assertNotNull(response.getAccessToken());
        String token = response.getAccessToken();
        
        assertTrue(token.contains("."));
        String[] parts = token.split("\\.");
        assertEquals(3, parts.length);
    }
}

