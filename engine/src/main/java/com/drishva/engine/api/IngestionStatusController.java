package com.drishva.engine.api;

import com.drishva.engine.auth.Creator;
import com.drishva.engine.auth.CreatorRepository;
import com.drishva.engine.ingestion.VideoRepository;
import java.util.Map;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Read-only ingestion status for the signed-in creator, consumed by the onboarding UI to show
 * progress while the channel + videos are pulled in the background.
 */
@RestController
@RequestMapping("/api/ingestion")
public class IngestionStatusController {

    private final CreatorRepository creatorRepository;
    private final VideoRepository videoRepository;

    public IngestionStatusController(
            CreatorRepository creatorRepository, VideoRepository videoRepository) {
        this.creatorRepository = creatorRepository;
        this.videoRepository = videoRepository;
    }

    @GetMapping("/status")
    public Map<String, Object> status(@AuthenticationPrincipal OAuth2User principal) {
        if (principal == null) {
            return Map.of("authenticated", false);
        }
        String sub = principal.getAttribute("sub");
        Creator creator = sub == null ? null : creatorRepository.findByGoogleSub(sub).orElse(null);
        if (creator == null) {
            return Map.of("authenticated", true, "connected", false);
        }
        long videoCount = videoRepository.countByCreatorId(creator.getId());
        return Map.of(
                "authenticated", true,
                "connected", true,
                "channelTitle", creator.getChannelTitle() == null ? "" : creator.getChannelTitle(),
                "channelId", creator.getChannelId() == null ? "" : creator.getChannelId(),
                "videoCount", videoCount);
    }
}
