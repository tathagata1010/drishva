package com.drishva.engine.auth;

import java.util.HashMap;
import java.util.Map;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Session/identity endpoint consumed by the Next.js BFF to render signed-in state.
 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    @GetMapping("/me")
    public Map<String, Object> me(@AuthenticationPrincipal OAuth2User principal) {
        if (principal == null) {
            return Map.of("authenticated", false);
        }
        Map<String, Object> out = new HashMap<>();
        out.put("authenticated", true);
        out.put("email", principal.getAttribute("email"));
        out.put("name", principal.getAttribute("name"));
        return out;
    }
}
