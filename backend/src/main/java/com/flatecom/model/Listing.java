package com.flatecom.model;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;
import java.util.*;

@Entity
@Table(name = "listings", indexes = {
    @Index(name = "idx_listing_sold", columnList = "sold"),
    @Index(name = "idx_listing_price", columnList = "price"),
    @Index(name = "idx_listing_type", columnList = "listingType"),
    @Index(name = "idx_listing_broker", columnList = "brokerId"),
    @Index(name = "idx_listing_location", columnList = "location")
})
@Data @NoArgsConstructor @AllArgsConstructor @Builder
public class Listing {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String title;

    @Column(nullable = false)
    private String listingType; // FLAT, PG, ROOM

    private String bhk; // 1BHK, 2BHK, 3BHK, Studio

    @Column(nullable = false)
    private Long price; // monthly rent INR

    private Long brokerage; // 0 = no brokerage

    @Column(nullable = false)
    private String location;

    private Double latitude;
    private Double longitude;

    @Column(columnDefinition = "TEXT")
    private String description;

    private Integer rooms;
    private Integer bathrooms;
    private Boolean kitchen;
    private Boolean furnished;

    // Amenities as comma-separated: Sofa,Fridge,WiFi,AC,WashingMachine,Parking,PowerBackup
    private String amenities;

    @Builder.Default
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "listing_colleges", joinColumns = @JoinColumn(name = "listing_id"))
    @Column(name = "college_name")
    private List<String> colleges = new ArrayList<>();

    @Builder.Default
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "listing_images", joinColumns = @JoinColumn(name = "listing_id"))
    @Column(name = "image_url")
    private List<String> images = new ArrayList<>();

    private String videoUrl; // AI tour video (slideshow from images)
    @Builder.Default
    private Boolean hasVideoTour = false;

    @Column(nullable = false)
    @Builder.Default
    private Boolean sold = false;

    @Column(nullable = false)
    private Long brokerId;

    private String brokerName;
    private String brokerPhone; // masked until unlock

    @Column(nullable = false)
    @Builder.Default
    private Long views = 0L;

    @Column(nullable = false, updatable = false)
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();
}
