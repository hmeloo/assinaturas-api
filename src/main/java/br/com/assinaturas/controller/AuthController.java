package br.com.assinaturas.controller;

import br.com.assinaturas.dto.response.TokenResponse;
import br.com.assinaturas.service.JwtIssuerService;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
@Tag(name = "Autenticação", description = "Endpoints de autenticação")
public class AuthController {

    private final JwtIssuerService jwtIssuerService;

    @PostMapping("/token")
    public ResponseEntity<TokenResponse> generateToken() {
        TokenResponse response = jwtIssuerService.generateToken();
        return ResponseEntity.ok(response);
    }
}

