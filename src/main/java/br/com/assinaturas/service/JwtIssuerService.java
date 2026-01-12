package br.com.assinaturas.service;

import br.com.assinaturas.dto.response.TokenResponse;
import br.com.assinaturas.exception.BusinessException;
import br.com.assinaturas.exception.ErrorMessages;
import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.NoSuchAlgorithmException;
import java.security.interfaces.RSAPrivateKey;
import java.security.spec.InvalidKeySpecException;
import java.security.spec.PKCS8EncodedKeySpec;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.List;

@Service
@Slf4j
public class JwtIssuerService {

    @Value("${JWT_PRIVATE_KEY_PATH:}")
    private Resource privateKeyResource;

    @Value("${JWT_PRIVATE_KEY_BASE64:}")
    private String privateKeyBase64;

    @Value("${JWT_ISSUER_URI:http://localhost:8080}")
    private String issuerUri;

    @Value("${JWT_AUDIENCE:assinaturas-api}")
    private String audience;

    @Value("${app.jwt.expiration-seconds:3600}")
    private long jwtExpirationSeconds;

    private RSAPrivateKey privateKey;

    public TokenResponse generateToken() {
        if (jwtExpirationSeconds <= 0) {
            throw new BusinessException("JWT_EXPIRATION_INVALID", ErrorMessages.INTERNAL_ERROR);
        }

        if (privateKey == null) {
            privateKey = loadPrivateKey();
        }
        RSAPrivateKey key = privateKey;

        Instant now = Instant.now();
        Instant expiration = now.plusSeconds(jwtExpirationSeconds);

        JWTClaimsSet claimsSet = new JWTClaimsSet.Builder()
                .subject("mock-user")
                .issuer(issuerUri)
                .audience(List.of(audience))
                .issueTime(Date.from(now))
                .expirationTime(Date.from(expiration))
                .claim("scope", "read:users read:subscriptions write:subscriptions")
                .claim("roles", List.of("USER"))
                .build();

        SignedJWT signedJWT = new SignedJWT(new JWSHeader(JWSAlgorithm.RS256), claimsSet);

        try {
            signedJWT.sign(new RSASSASigner(key));
        } catch (JOSEException e) {
            log.error("Erro ao assinar token JWT", e);
            throw new BusinessException("JWT_SIGN_ERROR", ErrorMessages.INTERNAL_ERROR);
        }

        return TokenResponse.builder()
                .accessToken(signedJWT.serialize())
                .tokenType("Bearer")
                .expiresIn(jwtExpirationSeconds)
                .build();
    }

    private RSAPrivateKey loadPrivateKey() {
        String content = resolveKeyContent();

        try {
            byte[] keyBytes = Base64.getDecoder().decode(content);
            PKCS8EncodedKeySpec spec = new PKCS8EncodedKeySpec(keyBytes);
            return (RSAPrivateKey) KeyFactory.getInstance("RSA").generatePrivate(spec);

        } catch (IllegalArgumentException e) {
            throw new BusinessException("JWT_PRIVATE_KEY_INVALID_BASE64", ErrorMessages.INTERNAL_ERROR);

        } catch (NoSuchAlgorithmException e) {
            throw new BusinessException("JWT_PRIVATE_KEY_RSA_NOT_AVAILABLE", ErrorMessages.JWT_PUBLIC_KEY_RSA_NOT_AVAILABLE);

        } catch (InvalidKeySpecException e) {
            throw new BusinessException("JWT_PRIVATE_KEY_INVALID_FORMAT", ErrorMessages.INTERNAL_ERROR);
        }
    }

    private String resolveKeyContent() {
        if (privateKeyBase64 != null && !privateKeyBase64.trim().isEmpty()) {
            return privateKeyBase64.trim();
        }

        if (privateKeyResource != null && privateKeyResource.exists()) {
            return readPem(privateKeyResource);
        }

        throw new BusinessException("JWT_PRIVATE_KEY_NOT_CONFIGURED", ErrorMessages.INTERNAL_ERROR);
    }

    private String readPem(Resource resource) {
        try {
            String pem = new String(resource.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            return pem
                    .replace("-----BEGIN PRIVATE KEY-----", "")
                    .replace("-----END PRIVATE KEY-----", "")
                    .replaceAll("\\s+", "");
        } catch (IOException e) {
            throw new BusinessException("JWT_PRIVATE_KEY_RESOURCE_READ_ERROR", ErrorMessages.INTERNAL_ERROR);
        }
    }
}
