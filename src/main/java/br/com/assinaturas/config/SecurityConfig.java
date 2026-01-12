package br.com.assinaturas.config;

import br.com.assinaturas.exception.BusinessException;
import br.com.assinaturas.exception.ErrorMessages;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.NoSuchAlgorithmException;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.InvalidKeySpecException;
import java.security.spec.X509EncodedKeySpec;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    @Value("${app.cors.allowed-origins}")
    private String allowedOrigins;

    @Value("${app.cors.allowed-methods}")
    private String allowedMethods;

    @Value("${app.cors.allowed-headers}")
    private String allowedHeaders;

    @Value("${app.cors.exposed-headers}")
    private String exposedHeaders;

    @Value("${app.cors.allow-credentials}")
    private boolean allowCredentials;

    @Value("${app.cors.max-age}")
    private long maxAge;

    @Value("${JWT_PUBLIC_KEY_BASE64:}")
    private String publicKeyBase64;

    @Value("${JWT_PUBLIC_KEY_PATH:}")
    private Resource publicKeyResource;

    @Bean
    public JwtDecoder jwtDecoder() {
        try {
            RSAPublicKey publicKey;

            if (publicKeyBase64 != null && !publicKeyBase64.trim().isEmpty()) {
                publicKey = loadPublicKeyFromBase64(publicKeyBase64.trim());
            } else if (publicKeyResource != null && publicKeyResource.exists()) {
                publicKey = loadPublicKeyFromResource(publicKeyResource);
            } else {
                throw new IllegalStateException(
                        "Chave pública JWT não configurada. Configure JWT_PUBLIC_KEY_BASE64 ou JWT_PUBLIC_KEY_PATH"
                );
            }

            return NimbusJwtDecoder.withPublicKey(publicKey).build();
        } catch (Exception e) {
            throw new IllegalStateException("Erro ao configurar JwtDecoder", e);
        }
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http, JwtDecoder jwtDecoder) throws Exception {
        http
                .csrf(csrf -> csrf.disable())
                .cors(cors -> cors.configurationSource(corsConfigurationSource()))
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/auth/token").permitAll()
                        .requestMatchers(HttpMethod.POST, "/users").permitAll()
                        .requestMatchers("/swagger-ui/**", "/v3/api-docs/**", "/swagger-ui.html").permitAll()
                        .requestMatchers("/actuator/**").permitAll()
                        .anyRequest().authenticated()
                )
                .oauth2ResourceServer(oauth2 -> oauth2.jwt(jwt -> jwt.decoder(jwtDecoder)));

        return http.build();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();
        configuration.setAllowedOrigins(csv(allowedOrigins));
        configuration.setAllowedMethods(csv(allowedMethods));
        configuration.setAllowedHeaders(csv(allowedHeaders));
        configuration.setExposedHeaders(csv(exposedHeaders));
        configuration.setAllowCredentials(allowCredentials);
        configuration.setMaxAge(maxAge);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }

    private static List<String> csv(String v) {
        return Arrays.stream(v.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toList();
    }

    private RSAPublicKey loadPublicKeyFromBase64(String keyBase64) {
        try {
            byte[] keyBytes = Base64.getDecoder().decode(keyBase64);
            X509EncodedKeySpec spec = new X509EncodedKeySpec(keyBytes);
            KeyFactory keyFactory = KeyFactory.getInstance("RSA");
            return (RSAPublicKey) keyFactory.generatePublic(spec);

        } catch (IllegalArgumentException e) {
            throw new BusinessException(ErrorMessages.JWT_PUBLIC_KEY_INVALID_BASE64, ErrorMessages.JWT_PUBLIC_KEY_INVALID_BASE64);

        } catch (NoSuchAlgorithmException e) {
            throw new BusinessException(ErrorMessages.JWT_PUBLIC_KEY_RSA_NOT_AVAILABLE, ErrorMessages.JWT_PUBLIC_KEY_RSA_NOT_AVAILABLE);

        } catch (InvalidKeySpecException e) {
            throw new BusinessException(ErrorMessages.JWT_PUBLIC_KEY_INVALID_FORMAT, ErrorMessages.JWT_PUBLIC_KEY_INVALID_FORMAT);
        }
    }

    private RSAPublicKey loadPublicKeyFromResource(Resource resource) {
        try {
            String keyContent = new String(resource.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            keyContent = keyContent
                    .replace("-----BEGIN PUBLIC KEY-----", "")
                    .replace("-----END PUBLIC KEY-----", "")
                    .replaceAll("\\s+", "");

            return loadPublicKeyFromBase64(keyContent);

        } catch (IOException e) {
            throw new BusinessException(ErrorMessages.JWT_PUBLIC_KEY_RESOURCE_READ_ERROR, ErrorMessages.JWT_PUBLIC_KEY_RESOURCE_READ_ERROR);
        }
    }
}
