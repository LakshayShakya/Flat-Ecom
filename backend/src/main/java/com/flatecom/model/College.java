package com.flatecom.model;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "colleges")
@Data @NoArgsConstructor @AllArgsConstructor @Builder
public class College {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String name;

    private String location; // e.g. "Patiala, Punjab"
    private String shortCode; // e.g. "THAPAR", "PEC"

    // Approximate coordinates for distance-based recommendation (km from listing)
    private Double latitude;
    private Double longitude;
}
