package com.flatecom.controller;

import com.flatecom.dto.Dtos.*;
import com.flatecom.service.ListingService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/listings")
public class ListingController {

    private final ListingService listingService;

    public ListingController(ListingService listingService) {
        this.listingService = listingService;
    }

    private Long uid(Authentication auth) {
        return auth == null ? null : (Long) auth.getPrincipal();
    }

    /** Public search - GET for easy CDN/proxy caching. */
    @GetMapping
    public ResponseEntity<PageResponse<ListingResponse>> search(
            @RequestParam(required = false) String college,
            @RequestParam(required = false) String location,
            @RequestParam(required = false) String listingType,
            @RequestParam(required = false) String bhk,
            @RequestParam(required = false) Long minPrice,
            @RequestParam(required = false) Long maxPrice,
            @RequestParam(required = false) Boolean noBrokerage,
            @RequestParam(required = false) Boolean furnished,
            @RequestParam(required = false) List<String> amenities,
            @RequestParam(required = false, defaultValue = "relevance") String sortBy,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "12") int size,
            Authentication auth) {
        ListingSearchRequest req = new ListingSearchRequest(college, location, listingType, bhk,
                minPrice, maxPrice, noBrokerage, furnished, amenities, sortBy, page, size);
        return ResponseEntity.ok(listingService.search(req, uid(auth)));
    }

    @PostMapping("/search")
    public ResponseEntity<PageResponse<ListingResponse>> searchPost(@RequestBody ListingSearchRequest req,
                                                                   Authentication auth) {
        return ResponseEntity.ok(listingService.search(req, uid(auth)));
    }

    @GetMapping("/featured")
    public ResponseEntity<List<ListingResponse>> featured() {
        return ResponseEntity.ok(listingService.featured());
    }

    @GetMapping("/locations")
    public ResponseEntity<List<String>> locations() {
        return ResponseEntity.ok(listingService.locations());
    }

    @GetMapping("/mine")
    public ResponseEntity<List<ListingResponse>> mine(Authentication auth) {
        return ResponseEntity.ok(listingService.mine((Long) auth.getPrincipal()));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ListingResponse> getOne(@PathVariable Long id, Authentication auth) {
        return ResponseEntity.ok(listingService.getOne(id, uid(auth)));
    }

    @PostMapping
    public ResponseEntity<ListingResponse> create(@Valid @RequestBody ListingRequest req, Authentication auth) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(listingService.create(req, (Long) auth.getPrincipal()));
    }

    @PatchMapping("/{id}/sold")
    public ResponseEntity<ListingResponse> markSold(@PathVariable Long id,
                                                    @Valid @RequestBody MarkSoldRequest req,
                                                    Authentication auth) {
        return ResponseEntity.ok(listingService.markSold(id, (Long) auth.getPrincipal(), req.sold()));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id, Authentication auth) {
        listingService.delete(id, (Long) auth.getPrincipal());
        return ResponseEntity.noContent().build();
    }
}
