package com.drishva.engine.api;

import com.drishva.engine.auth.Creator;
import com.drishva.engine.auth.CreatorRepository;
import com.drishva.engine.diagnosis.Diagnosis;
import com.drishva.engine.diagnosis.DiagnosisRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Map;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Returns the signed-in creator's latest Creator Diagnosis for the app UI. Read-only; the artifact
 * itself is produced asynchronously by the {@code GENERATE_DIAGNOSIS} workflow.
 */
@RestController
@RequestMapping("/api/diagnosis")
public class DiagnosisController {

    private final CreatorRepository creatorRepository;
    private final DiagnosisRepository diagnosisRepository;
    private final ObjectMapper mapper;

    public DiagnosisController(
            CreatorRepository creatorRepository,
            DiagnosisRepository diagnosisRepository,
            ObjectMapper mapper) {
        this.creatorRepository = creatorRepository;
        this.diagnosisRepository = diagnosisRepository;
        this.mapper = mapper;
    }

    @GetMapping
    public Map<String, Object> latest(@AuthenticationPrincipal OAuth2User principal) throws Exception {
        if (principal == null) {
            return Map.of("authenticated", false);
        }
        String sub = principal.getAttribute("sub");
        Creator creator = sub == null ? null : creatorRepository.findByGoogleSub(sub).orElse(null);
        if (creator == null) {
            return Map.of("authenticated", true, "connected", false);
        }
        Diagnosis diagnosis =
                diagnosisRepository.findFirstByCreatorIdOrderByVersionDesc(creator.getId()).orElse(null);
        if (diagnosis == null) {
            return Map.of("authenticated", true, "connected", true, "ready", false);
        }
        return Map.of(
                "authenticated", true,
                "connected", true,
                "ready", true,
                "version", diagnosis.getVersion(),
                "blindSpot", diagnosis.getBlindSpot() == null ? "" : diagnosis.getBlindSpot(),
                "generatedAt", diagnosis.getGeneratedAt().toString(),
                "body", mapper.readValue(diagnosis.getBody(), Object.class));
    }
}
