package com.flatecom.controller;

import com.flatecom.dto.Dtos.*;
import com.flatecom.model.College;
import com.flatecom.repository.CollegeRepository;
import com.flatecom.service.ListingService;
import com.flatecom.service.RoommateService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
public class MiscController {

    private final CollegeRepository collegeRepository;
    private final RoommateService roommateService;
    private final ListingService listingService;

    public MiscController(CollegeRepository collegeRepository, RoommateService roommateService,
                          ListingService listingService) {
        this.collegeRepository = collegeRepository;
        this.roommateService = roommateService;
        this.listingService = listingService;
    }

    // ---------------- colleges ----------------
    @GetMapping("/api/colleges")
    public ResponseEntity<List<CollegeResponse>> colleges() {
        return ResponseEntity.ok(collegeRepository.findAll().stream()
                .map(c -> new CollegeResponse(c.getId(), c.getName(), c.getLocation(), c.getShortCode()))
                .toList());
    }

    // ---------------- roommates ----------------
    @GetMapping("/api/roommates")
    public ResponseEntity<List<RoommateResponse>> roommates(@RequestParam(required = false) String college) {
        return ResponseEntity.ok(roommateService.list(college));
    }

    @PostMapping("/api/roommates")
    public ResponseEntity<RoommateResponse> createRoommate(@Valid @RequestBody RoommateRequest req,
                                                           Authentication auth) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(roommateService.create(req, (Long) auth.getPrincipal()));
    }

    @DeleteMapping("/api/roommates/{id}")
    public ResponseEntity<Void> deleteRoommate(@PathVariable Long id, Authentication auth) {
        roommateService.delete(id, (Long) auth.getPrincipal());
        return ResponseEntity.noContent().build();
    }

    // ---------------- brokers ----------------
    @GetMapping("/api/brokers/leaderboard")
    public ResponseEntity<List<BrokerLeaderboardEntry>> leaderboard() {
        return ResponseEntity.ok(listingService.leaderboard());
    }

    @GetMapping("/api/brokers/me/stats")
    public ResponseEntity<BrokerStatsResponse> myStats(Authentication auth) {
        return ResponseEntity.ok(listingService.brokerStats((Long) auth.getPrincipal()));
    }

    // ---------------- public stats ----------------
    @GetMapping("/api/stats")
    public ResponseEntity<PublicStats> stats() {
        PublicStats s = listingService.stats();
        return ResponseEntity.ok(new PublicStats(s.totalListings(), s.activeListings(),
                roommateService.count(), s.colleges(), s.brokers()));
    }
}
