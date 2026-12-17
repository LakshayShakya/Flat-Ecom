package com.flatecom.model;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "roommate_posts", indexes = {
    @Index(name = "idx_roommate_college", columnList = "college"),
    @Index(name = "idx_roommate_location", columnList = "location")
})
@Data @NoArgsConstructor @AllArgsConstructor @Builder
public class RoommatePost {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long userId;

    @Column(nullable = false)
    private String title;

    @Column(columnDefinition = "TEXT")
    private String description; // what they have + what they need

    private String college;
    private String location;
    private Long budget; // per person
    private Integer roommatesNeeded;
    private String contactPhone;

    @Column(nullable = false, updatable = false)
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();
}
