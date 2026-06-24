package com.drishva.engine.auth;

import java.time.Instant;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClient;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Upserts the creator and persists their OAuth refresh token on each successful Google sign-in.
 *
 * <p>Channel metadata, videos, and analytics are pulled later by the ingestion module — this
 * service only establishes identity + stored credentials.
 */
@Service
public class CreatorService {

    private final CreatorRepository creatorRepository;
    private final OAuthTokenRepository tokenRepository;

    public CreatorService(CreatorRepository creatorRepository, OAuthTokenRepository tokenRepository) {
        this.creatorRepository = creatorRepository;
        this.tokenRepository = tokenRepository;
    }

    @Transactional
    public Creator onLogin(OAuth2User user, OAuth2AuthorizedClient authorizedClient) {
        String sub = stringAttr(user, "sub");
        String email = stringAttr(user, "email");

        Creator creator =
                creatorRepository.findByGoogleSub(sub).orElseGet(Creator::new);
        creator.setGoogleSub(sub);
        creator.setEmail(email);
        creator.setUpdatedAt(Instant.now());
        creator = creatorRepository.save(creator);

        persistToken(creator, authorizedClient);
        return creator;
    }

    private void persistToken(Creator creator, OAuth2AuthorizedClient authorizedClient) {
        if (authorizedClient == null) {
            return;
        }
        OAuthToken token =
                tokenRepository
                        .findByCreatorIdAndProvider(creator.getId(), "google")
                        .orElseGet(OAuthToken::new);
        token.setCreatorId(creator.getId());
        token.setProvider("google");

        // Refresh token is only returned on first consent; prompt=consent forces it each time.
        if (authorizedClient.getRefreshToken() != null) {
            token.setRefreshToken(authorizedClient.getRefreshToken().getTokenValue());
        }
        if (authorizedClient.getAccessToken() != null) {
            token.setScope(String.join(" ", authorizedClient.getAccessToken().getScopes()));
            token.setExpiresAt(authorizedClient.getAccessToken().getExpiresAt());
        }
        token.setUpdatedAt(Instant.now());
        tokenRepository.save(token);
    }

    private static String stringAttr(OAuth2User user, String name) {
        if (user instanceof OidcUser oidc) {
            Object value = oidc.getClaims().get(name);
            if (value != null) {
                return value.toString();
            }
        }
        Object value = user.getAttribute(name);
        return value != null ? value.toString() : null;
    }
}
