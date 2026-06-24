package com.drishva.engine.auth;

import com.drishva.engine.workflow.JobService;
import com.drishva.engine.workflow.JobType;
import java.time.Instant;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClient;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Upserts the creator and persists their OAuth refresh token on each successful Google sign-in, then
 * kicks off ingestion.
 *
 * <p>Channel metadata, videos, and analytics are pulled asynchronously by the ingestion module —
 * this service only establishes identity + stored credentials and enqueues the first job.
 */
@Service
public class CreatorService {

    private static final Logger log = LoggerFactory.getLogger(CreatorService.class);

    private final CreatorRepository creatorRepository;
    private final OAuthTokenRepository tokenRepository;
    private final JobService jobService;

    public CreatorService(
            CreatorRepository creatorRepository,
            OAuthTokenRepository tokenRepository,
            JobService jobService) {
        this.creatorRepository = creatorRepository;
        this.tokenRepository = tokenRepository;
        this.jobService = jobService;
    }

    @Transactional
    public Creator onLogin(OAuth2User user, OAuth2AuthorizedClient authorizedClient) {
        String sub = stringAttr(user, "sub");
        String email = stringAttr(user, "email");

        Creator creator = creatorRepository.findByGoogleSub(sub).orElseGet(Creator::new);
        creator.setGoogleSub(sub);
        creator.setEmail(email);
        creator.setUpdatedAt(Instant.now());
        creator = creatorRepository.save(creator);

        persistToken(creator, authorizedClient);

        // Kick off ingestion: pull the channel, then its videos. Idempotent on re-login.
        jobService.enqueue(JobType.IMPORT_CHANNEL, "{\"creatorId\":\"" + creator.getId() + "\"}");
        log.info("Enqueued IMPORT_CHANNEL for creator {}", creator.getId());

        return creator;
    }

    /** Update channel identity discovered during ingestion. */
    @Transactional
    public void updateChannel(UUID creatorId, String channelId, String channelTitle) {
        creatorRepository
                .findById(creatorId)
                .ifPresent(
                        creator -> {
                            creator.setChannelId(channelId);
                            creator.setChannelTitle(channelTitle);
                            creator.setUpdatedAt(Instant.now());
                        });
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
