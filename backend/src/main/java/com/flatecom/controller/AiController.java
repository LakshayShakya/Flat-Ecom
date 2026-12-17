package com.flatecom.controller;

import com.flatecom.dto.Dtos.*;
import com.flatecom.service.AiService;
import com.flatecom.service.RecommendationService;
import com.flatecom.service.TourService;
import jakarta.validation.Valid;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/ai")
public class AiController {

    private final AiService aiService;
    private final RecommendationService recommendationService;
    private final TourService tourService;

    public AiController(AiService aiService, RecommendationService recommendationService,
                        TourService tourService) {
        this.aiService = aiService;
        this.recommendationService = recommendationService;
        this.tourService = tourService;
    }

    /** Paste a broker WhatsApp message -> structured listing draft. */
    @PostMapping("/parse-message")
    public ParsedListing parse(@Valid @RequestBody ParseMessageRequest req) {
        return aiService.parseBrokerMessage(req.message());
    }

    /** Public: AI-ranked, explained recommendations for a college + budget. */
    @PostMapping("/recommend")
    public RecommendationResponse recommend(@Valid @RequestBody RecommendRequest req, Authentication auth) {
        Long uid = auth == null ? null : (Long) auth.getPrincipal();
        return recommendationService.recommend(req, uid);
    }

    /** AI video tour manifest (Rs 40 add-on). */
    @GetMapping("/tour/{listingId}")
    public TourService.TourManifest tour(@PathVariable Long listingId, Authentication auth) {
        Long uid = auth == null ? null : (Long) auth.getPrincipal();
        return tourService.build(listingId, uid);
    }
}
