package com.flatecom.model;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "payments", indexes = {
    @Index(name = "idx_payment_user", columnList = "userId"),
    @Index(name = "idx_payment_status", columnList = "status")
})
@Data @NoArgsConstructor @AllArgsConstructor @Builder
public class Payment {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long userId;

    @Column(nullable = false)
    private String type; // CONTACT_UNLOCK, LISTING_PICTURES, LISTING_VIDEO

    @Column(nullable = false)
    private Long amount; // INR

    @Column(nullable = false)
    private String status; // PENDING, COMPLETED, FAILED

    private String razorpayOrderId;
    private String razorpayPaymentId;

    private Long listingId; // for listing-related payments

    @Column(nullable = false, updatable = false)
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();
}
