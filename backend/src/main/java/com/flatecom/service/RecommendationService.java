package com.flatecom.service;

import com.flatecom.dto.Dtos.*;
import com.flatecom.model.College;
import com.flatecom.model.Listing;
import com.flatecom.repository.CollegeRepository;
import com.flatecom.repository.ListingRepository;
import com.flatecom.util.GlobalExceptionHandler.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.time.temporal.ChronoUnit;
import java.util.*;

/**
 * Explainable, deterministic ranking engine.
 *
 * Score = distance(0-40) + budget fit(0-25) + amenities(0-20) + type match(0-5)
 *         + no-brokerage bonus(0-5) + freshness(0-5)   => max 100
 *
 * Deterministic scoring (rather than an LLM call per request) keeps p99 latency low,
 * costs nothing per request, and can be cached - the LLM is only used to write the
 * human-friendly explanation sentence.
 */
@Service
public class RecommendationService {

    private final ListingRepository listingRepository;
    private final CollegeRepository collegeRepository;
    private final ListingService listingService;
    private final AiService aiService;

    public RecommendationService(ListingRepository listingRepository, CollegeRepository collegeRepository,
                                 ListingService listingService, AiService aiService) {
        this.listingRepository = listingRepository;
        this.collegeRepository = collegeRepository;
        this.listingService = listingService;
        this.aiService = aiService;
    }

    public RecommendationResponse recommend(RecommendRequest req, Long viewerId) {
        College college = collegeRepository.findByNameIgnoreCase(req.college())
                .orElseThrow(() -> new ApiException("Unknown college: " + req.college(), HttpStatus.BAD_REQUEST));

        List<Listing> all = listingRepository
                .findBySoldFalse(org.springframework.data.domain.PageRequest.of(0, 500)).getContent();
        List<Listing> candidates = all.stream()
                .filter(l -> l.getColleges() != null && l.getColleges().stream()
                        .anyMatch(c -> c.equalsIgnoreCase(req.college())))
                .toList();
        if (candidates.isEmpty()) candidates = all;

        List<ScoredListing> scored = new ArrayList<>();
        for (Listing l : candidates) {
            if (Boolean.TRUE.equals(l.getSold())) continue;
            if (req.listingType() != null && !req.listingType().isBlank()
                    && !req.listingType().equalsIgnoreCase(l.getListingType())) continue;

            List<String> reasons = new ArrayList<>();
            double score = 0;

            // 1) Distance to college (40 pts). 0km => 40, 8km => ~0
            if (college.getLatitude() != null && l.getLatitude() != null) {
                double km = ListingService.haversine(college.getLatitude(), college.getLongitude(),
                        l.getLatitude(), l.getLongitude());
                if (req.maxDistanceKm() != null && km > req.maxDistanceKm()) continue;
                double distScore = Math.max(0, 40 * Math.exp(-km / 4.0));
                score += distScore;
                if (km <= 2) reasons.add(String.format("Only %.1f km from %s", km, college.getShortCode()));
                else if (km <= 5) reasons.add(String.format("%.1f km from campus - easy commute", km));
                else reasons.add(String.format("%.1f km from %s", km, college.getShortCode()));
            } else {
                score += 15;
            }

            // 2) Budget fit (25 pts)
            if (req.budget() != null && req.budget() > 0) {
                if (l.getPrice() <= req.budget()) {
                    double slack = (req.budget() - l.getPrice()) / (double) req.budget();
                    score += 25 - Math.min(12, slack * 25); // reward using the budget, not just "cheapest"
                    if (slack <= 0.15) reasons.add("Fits your budget at Rs " + l.getPrice() + "/month");
                } else {
                    double over = (l.getPrice() - req.budget()) / (double) req.budget();
                    if (over > 0.35) continue; // hard cut: >35% over budget
                    score += Math.max(0, 12 - over * 30);
                    reasons.add("Slightly above budget (Rs " + l.getPrice() + ")");
                }
            } else score += 12;

            // 3) Amenities (20 pts)
            if (req.mustHaveAmenities() != null && !req.mustHaveAmenities().isEmpty()) {
                Set<String> have = new HashSet<>();
                if (l.getAmenities() != null) for (String a : l.getAmenities().split(",")) have.add(a.trim().toLowerCase());
                long matched = req.mustHaveAmenities().stream()
                        .filter(a -> have.contains(a.toLowerCase())).count();
                score += 20.0 * matched / req.mustHaveAmenities().size();
                if (matched == req.mustHaveAmenities().size()) reasons.add("Has all your must-haves");
                else if (matched > 0) reasons.add(matched + "/" + req.mustHaveAmenities().size() + " must-have amenities");
            } else score += 10;

            // 4) Type match (5)
            if (req.listingType() != null && req.listingType().equalsIgnoreCase(l.getListingType())) score += 5;
            else score += 3;

            // 5) No-brokerage bonus (5)
            if (l.getBrokerage() == null || l.getBrokerage() == 0) {
                score += 5;
                reasons.add("No brokerage");
            }

            // 6) Freshness (5) - new listings surface faster
            long days = l.getCreatedAt() == null ? 0
                    : Math.max(0, ChronoUnit.DAYS.between(l.getCreatedAt(), java.time.LocalDateTime.now()));
            score += Math.max(0, 5 - days * 0.5);

            scored.add(new ScoredListing(listingService.toDto(l, college, false), Math.round(score * 10) / 10.0, reasons));
        }

        scored.sort(Comparator.comparingDouble(ScoredListing::score).reversed());
        List<ScoredListing> top = scored.stream().limit(8).toList();

        List<String> titles = top.stream().map(s -> s.listing().title()).toList();
        String explanation = aiService.explainRecommendations(req.college(), req.budget(), titles);
        return new RecommendationResponse(top, explanation);
    }
}
