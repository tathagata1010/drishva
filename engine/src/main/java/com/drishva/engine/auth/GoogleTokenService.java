package com.drishva.engine.auth;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Instant;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;

/**
 * Exchanges a creator's stored Google refresh token for a fresh access token.
 *
 * <p>Restart-safe: relies only on the refresh token persisted in {@code oauth_tokens}, not on
 * Spring's in-memory authorized-client store. This is what background ingestion uses to call
 * YouTube on the creator's behalf long after the interactive login.
 */
@Service
public class GoogleTokenService {

    private static final Logger log = LoggerFactory.getLogger(GoogleTokenService.class);
    private static final String TOKEN_URI = "https://oauth2.googleapis.com/token";

    private final OAuthTokenRepository tokenRepository;
    private final ObjectMapper objectMapper;
    private final RestClient restClient;
    private final String clientId;
    private final String clientSecret;

    public GoogleTokenService(
            OAuthTokenRepository tokenRepository,
            ObjectMapper objectMapper,
            @Value("${spring.security.oauth2.client.registration.google.client-id}") String clientId,
            @Value("${spring.security.oauth2.client.registration.google.client-secret}")
                    String clientSecret) {
        this.tokenRepository = tokenRepository;
        this.objectMapper = objectMapper;
        this.restClient = RestClient.create();
        this.clientId = clientId;
        this.clientSecret = clientSecret;
    }

    /**
     * @return a valid access token for the creator, refreshing via Google as needed.
     * @throws TokenUnavailableException if no usable refresh token exists (creator must re-connect).
     */
    @Transactional
    public String getAccessToken(UUID creatorId) {
        OAuthToken token =
                tokenRepository
                        .findByCreatorIdAndProvider(creatorId, "google")
                        .orElseThrow(
                                () ->
                                        new TokenUnavailableException(
                                                "No Google token stored for creator " + creatorId));

        if (token.getRefreshToken() == null || token.getRefreshToken().isBlank()) {
            throw new TokenUnavailableException(
                    "No refresh token for creator " + creatorId + " — re-authorization required");
        }

        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("client_id", clientId);
        form.add("client_secret", clientSecret);
        form.add("refresh_token", token.getRefreshToken());
        form.add("grant_type", "refresh_token");

        String body;
        try {
            body =
                    restClient
                            .post()
                            .uri(TOKEN_URI)
                            .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                            .body(form)
                            .retrieve()
                            .body(String.class);
        } catch (Exception e) {
            // invalid_grant => the user revoked access or the refresh token expired.
            log.warn("Token refresh failed for creator {}: {}", creatorId, e.toString());
            throw new TokenUnavailableException("Token refresh failed for creator " + creatorId, e);
        }

        try {
            JsonNode node = objectMapper.readTree(body);
            String accessToken = node.path("access_token").asText(null);
            if (accessToken == null) {
                throw new TokenUnavailableException("No access_token in Google response");
            }
            long expiresIn = node.path("expires_in").asLong(3600);
            token.setExpiresAt(Instant.now().plusSeconds(expiresIn));
            token.setUpdatedAt(Instant.now());
            return accessToken;
        } catch (TokenUnavailableException e) {
            throw e;
        } catch (Exception e) {
            throw new TokenUnavailableException("Unable to parse Google token response", e);
        }
    }
}
