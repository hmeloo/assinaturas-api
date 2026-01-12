package br.com.assinaturas.controller;

import br.com.assinaturas.dto.response.TokenResponse;
import br.com.assinaturas.service.JwtIssuerService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.ResponseEntity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthControllerTest {

    @Mock
    private JwtIssuerService jwtIssuerService;

    @InjectMocks
    private AuthController authController;

    private TokenResponse tokenResponse;

    @BeforeEach
    void setUp() {
        tokenResponse = TokenResponse.builder()
            .accessToken("mock-jwt-token")
            .tokenType("Bearer")
            .expiresIn(3600L)
            .build();
    }

    @Test
    void shouldGenerateTokenSuccessfully() {
        when(jwtIssuerService.generateToken()).thenReturn(tokenResponse);

        ResponseEntity<TokenResponse> response = authController.generateToken();

        assertNotNull(response);
        assertEquals(200, response.getStatusCode().value());
        assertNotNull(response.getBody());
        assertEquals("mock-jwt-token", response.getBody().getAccessToken());
        assertEquals("Bearer", response.getBody().getTokenType());
        assertEquals(3600L, response.getBody().getExpiresIn());
        verify(jwtIssuerService, times(1)).generateToken();
    }

    @Test
    void shouldReturnTokenWithCorrectFormat() {
        TokenResponse customResponse = TokenResponse.builder()
            .accessToken("custom-token")
            .tokenType("Bearer")
            .expiresIn(7200L)
            .build();

        when(jwtIssuerService.generateToken()).thenReturn(customResponse);

        ResponseEntity<TokenResponse> response = authController.generateToken();

        assertNotNull(response.getBody());
        assertEquals("custom-token", response.getBody().getAccessToken());
        assertEquals("Bearer", response.getBody().getTokenType());
        assertEquals(7200L, response.getBody().getExpiresIn());
    }
}

