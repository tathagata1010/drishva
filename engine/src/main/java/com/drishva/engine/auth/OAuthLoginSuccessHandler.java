package com.drishva.engine.auth;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClient;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientService;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.web.authentication.SimpleUrlAuthenticationSuccessHandler;
import org.springframework.stereotype.Component;

/**
 * On successful Google sign-in: persist the creator + refresh token, then redirect the browser to
 * the frontend onboarding flow.
 */
@Component
public class OAuthLoginSuccessHandler extends SimpleUrlAuthenticationSuccessHandler {

    private final OAuth2AuthorizedClientService authorizedClientService;
    private final CreatorService creatorService;
    private final String frontendUrl;

    public OAuthLoginSuccessHandler(
            OAuth2AuthorizedClientService authorizedClientService,
            CreatorService creatorService,
            @Value("${drishva.web.frontend-url:http://localhost:3000}") String frontendUrl) {
        this.authorizedClientService = authorizedClientService;
        this.creatorService = creatorService;
        this.frontendUrl = frontendUrl;
    }

    @Override
    public void onAuthenticationSuccess(
            HttpServletRequest request, HttpServletResponse response, Authentication authentication)
            throws IOException, ServletException {

        if (authentication instanceof OAuth2AuthenticationToken token) {
            OAuth2AuthorizedClient client =
                    authorizedClientService.loadAuthorizedClient(
                            token.getAuthorizedClientRegistrationId(), token.getName());
            creatorService.onLogin(token.getPrincipal(), client);
        }

        getRedirectStrategy().sendRedirect(request, response, frontendUrl + "/onboarding");
    }
}
