package com.flatecom;

import com.flatecom.dto.Dtos.*;
import com.flatecom.model.College;
import com.flatecom.model.Listing;
import com.flatecom.repository.CollegeRepository;
import com.flatecom.repository.ListingRepository;
import com.flatecom.service.AiService;
import com.flatecom.service.ListingService;
import com.flatecom.service.RecommendationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

class RecommendationTest {

    private ListingRepository listingRepository;
    private CollegeRepository collegeRepository;
    private RecommendationService service;

    private final College tiet = College.builder().id(1L).name("Thapar Institute of Engineering & Technology")
            .shortCode("TIET").latitude(30.3540).longitude(76.3680).build();

    @BeforeEach
    void setup() {
        listingRepository = Mockito.mock(ListingRepository.class);
        collegeRepository = Mockito.mock(CollegeRepository.class);
        AiService aiService = Mockito.mock(AiService.class);
        Mockito.when(aiService.explainRecommendations(Mockito.any(), Mockito.any(), Mockito.any()))
                .thenReturn("Explanation");
        Mockito.when(collegeRepository.findByNameIgnoreCase(tiet.getName())).thenReturn(Optional.of(tiet));
        ListingService listingService = new ListingService(listingRepository, collegeRepository,
                Mockito.mock(com.flatecom.repository.UserRepository.class),
                Mockito.mock(com.flatecom.repository.PaymentRepository.class));
        service = new RecommendationService(listingRepository, collegeRepository, listingService, aiService);
    }

    private Listing listing(long id, long price, double lat, double lng, String amenities, List<String> colleges) {
        return Listing.builder().id(id).title("Listing " + id).listingType("FLAT").bhk("1BHK")
                .price(price).brokerage(0L).location("Patiala").latitude(lat).longitude(lng)
                .amenities(amenities).colleges(new ArrayList<>(colleges)).images(new ArrayList<>())
                .brokerId(9L).brokerName("B").brokerPhone("9876543210").sold(false).views(0L)
                .createdAt(LocalDateTime.now()).build();
    }

    @Test
    @DisplayName("closer + in-budget + amenity-complete listings rank first")
    void ranksByCompositeScore() {
        Listing near = listing(1, 9000, 30.3545, 76.3685, "Fridge,Sofa,WiFi", List.of(tiet.getName()));
        Listing far = listing(2, 9000, 30.5200, 76.6500, "Fridge,Sofa,WiFi", List.of(tiet.getName()));
        Listing overBudget = listing(3, 30000, 30.3541, 76.3681, "Fridge,Sofa,WiFi", List.of(tiet.getName()));

        Mockito.when(listingRepository.findBySoldFalse(Mockito.any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(near, far, overBudget)));

        RecommendationResponse res = service.recommend(
                new RecommendRequest(tiet.getName(), 10000L, "FLAT", List.of("Fridge"), null), null);

        assertThat(res.items()).isNotEmpty();
        assertThat(res.items().get(0).listing().id()).isEqualTo(1L);
        // 35% over budget => dropped
        assertThat(res.items()).noneMatch(s -> s.listing().id() == 3L);
        assertThat(res.items().get(0).score()).isGreaterThan(res.items().get(1).score());
        assertThat(res.items().get(0).reasons()).anyMatch(r -> r.contains("km"));
    }

    @Test
    @DisplayName("distance score decays with distance")
    void distanceDecay() {
        Listing veryNear = listing(1, 9000, 30.3542, 76.3682, "", List.of(tiet.getName()));
        Listing mid = listing(2, 9000, 30.3900, 76.4000, "", List.of(tiet.getName()));
        Mockito.when(listingRepository.findBySoldFalse(Mockito.any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(mid, veryNear)));

        RecommendationResponse res = service.recommend(
                new RecommendRequest(tiet.getName(), 10000L, null, List.of(), null), null);

        assertThat(res.items().get(0).listing().id()).isEqualTo(1L);
    }

    @Test
    @DisplayName("maxDistanceKm filter removes far listings")
    void distanceFilter() {
        Listing near = listing(1, 9000, 30.3542, 76.3682, "", List.of(tiet.getName()));
        Listing far = listing(2, 9000, 30.5200, 76.6500, "", List.of(tiet.getName()));
        Mockito.when(listingRepository.findBySoldFalse(Mockito.any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(near, far)));

        RecommendationResponse res = service.recommend(
                new RecommendRequest(tiet.getName(), 10000L, null, List.of(), 5), null);

        assertThat(res.items()).extracting(s -> s.listing().id()).containsExactly(1L);
    }
}
