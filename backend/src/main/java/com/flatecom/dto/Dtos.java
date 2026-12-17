package com.flatecom.dto;

import jakarta.validation.constraints.*;

import java.time.LocalDateTime;
import java.util.List;

/** All request/response contracts in one place for easy review. */
public final class Dtos {

    private Dtos() {}

    // ---------------- Auth ----------------
    public record SendOtpRequest(
            @NotBlank @Pattern(regexp = "^[6-9]\\d{9}$", message = "Enter a valid 10-digit Indian mobile number")
            String phone) {}

    public record SendOtpResponse(String message, String devOtp) {}

    public record VerifyOtpRequest(
            @NotBlank @Pattern(regexp = "^[6-9]\\d{9}$") String phone,
            @NotBlank @Size(min = 6, max = 6) String otp,
            String name,
            String role,           // STUDENT | BROKER | OWNER (default STUDENT)
            String aadhaar          // 12 digits, optional at signup, stored masked
    ) {}

    public record UserResponse(Long id, String name, String phone, String role,
                               boolean verified, boolean contactUnlocked,
                               String aadhaarMasked, LocalDateTime createdAt) {}

    public record AuthResponse(String token, UserResponse user) {}

    // ---------------- Colleges ----------------
    public record CollegeResponse(Long id, String name, String location, String shortCode) {}

    // ---------------- Listings ----------------
    public record ListingRequest(
            @NotBlank String title,
            @NotBlank String listingType,   // FLAT | PG | ROOM
            String bhk,
            @NotNull @Min(0) Long price,
            @Min(0) Long brokerage,
            @NotBlank String location,
            Double latitude,
            Double longitude,
            String description,
            Integer rooms,
            Integer bathrooms,
            Boolean kitchen,
            Boolean furnished,
            List<String> amenities,
            List<String> colleges,
            List<String> images
    ) {}

    public record ListingResponse(
            Long id, String title, String listingType, String bhk,
            Long price, Long brokerage, String location,
            Double latitude, Double longitude, String description,
            Integer rooms, Integer bathrooms, Boolean kitchen, Boolean furnished,
            List<String> amenities, List<String> colleges, List<String> images,
            String videoUrl, Boolean hasVideoTour, Boolean sold,
            Long brokerId, String brokerName, String brokerPhone,
            boolean contactUnlocked, Long views, LocalDateTime createdAt,
            Double distanceKm, Double aiScore
    ) {}

    public record ListingSearchRequest(
            String college,
            String location,
            String listingType,
            String bhk,
            Long minPrice,
            Long maxPrice,
            Boolean noBrokerage,
            Boolean furnished,
            List<String> amenities,
            String sortBy,     // relevance | price_asc | price_desc | newest
            int page,
            int size
    ) {}

    public record PageResponse<T>(List<T> content, int page, int size, long totalElements, int totalPages) {}

    public record RecommendRequest(
            @NotBlank String college,
            Long budget,
            String listingType,
            List<String> mustHaveAmenities,
            Integer maxDistanceKm) {}

    public record RecommendationResponse(List<ScoredListing> items, String explanation) {}

    public record ScoredListing(ListingResponse listing, double score, List<String> reasons) {}

    // ---------------- Marketplace message parsing (AI) ----------------
    public record ParseMessageRequest(@NotBlank String message) {}

    public record ParsedListing(
            String title, String listingType, String bhk, Long price, Long brokerage,
            String location, Integer rooms, Integer bathrooms, Boolean kitchen,
            Boolean furnished, List<String> amenities, List<String> colleges,
            String description, String suggestedBrokerMessage, double confidence) {}

    // ---------------- Roommates ----------------
    public record RoommateRequest(
            @NotBlank String title,
            @NotBlank String description,
            String college,
            String location,
            Long budget,
            Integer roommatesNeeded,
            String contactPhone) {}

    public record RoommateResponse(Long id, Long userId, String title, String description,
                                   String college, String location, Long budget,
                                   Integer roommatesNeeded, String contactPhone,
                                   LocalDateTime createdAt) {}

    // ---------------- Chat ----------------
    public record ChatSendRequest(@NotNull Long listingId, @NotBlank String message) {}

    public record ChatMessageResponse(Long id, Long listingId, Long senderId, Long receiverId,
                                      String message, Boolean read, LocalDateTime createdAt) {}

    // ---------------- Payments ----------------
    public record CreateOrderRequest(@NotBlank String type, Long listingId) {}

    public record OrderResponse(String orderId, Long amount, String currency,
                                String razorpayKeyId, String status, String mockPaymentId) {}

    public record VerifyPaymentRequest(@NotBlank String orderId,
                                       @NotBlank String razorpayPaymentId,
                                       String signature) {}

    public record PaymentResponse(Long id, String type, Long amount, String status, LocalDateTime createdAt) {}

    // ---------------- Broker ----------------
    public record BrokerLeaderboardEntry(int rank, Long brokerId, String brokerName,
                                         long flatsSold, long activeListings, long score) {}

    public record MarkSoldRequest(@NotNull Boolean sold) {}

    public record BrokerStatsResponse(Long brokerId, String brokerName, long flatsSold,
                                      long activeListings, long totalListings,
                                      long score, int rank, long views) {}

    // ---------------- Stats ----------------
    public record PublicStats(long totalListings, long activeListings, long roommatePosts,
                              long colleges, long brokers) {}
}
