package com.flatecom;

import com.flatecom.dto.Dtos.ParsedListing;
import com.flatecom.model.College;
import com.flatecom.repository.CollegeRepository;
import com.flatecom.service.AiService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** The heuristic extractor must work with zero API key and zero network. */
class AiParserTest {

    private AiService aiService;

    @BeforeEach
    void setUp() {
        CollegeRepository repo = Mockito.mock(CollegeRepository.class);
        Mockito.when(repo.findAll()).thenReturn(List.of(
                College.builder().id(1L).name("Thapar Institute of Engineering & Technology")
                        .shortCode("TIET").build(),
                College.builder().id(2L).name("Chitkara University").shortCode("CHITKARA").build()));
        // no API key configured -> heuristic path
        aiService = new AiService(repo);
    }

    @Test
    @DisplayName("extracts rent, brokerage, BHK, amenities and college from a forwarded message")
    void parsesFullBrokerMessage() {
        String msg = "URGENT 2BHK fully furnished flat near Thapar University Patiala. "
                + "Rent ₹15,000 per month, brokerage 8000. 2 bathroom, kitchen, sofa, fridge, AC, wifi, "
                + "washing machine, parking. Walking distance from TIET gate. Call 9876543210";

        ParsedListing p = aiService.parseBrokerMessage(msg);

        assertThat(p.price()).isEqualTo(15000L);
        assertThat(p.brokerage()).isEqualTo(8000L);
        assertThat(p.bhk()).isEqualTo("2BHK");
        assertThat(p.listingType()).isEqualTo("FLAT");
        assertThat(p.bathrooms()).isEqualTo(2);
        assertThat(p.amenities()).contains("Sofa", "Fridge", "AC", "WiFi", "WashingMachine", "Parking");
        assertThat(p.colleges()).contains("Thapar Institute of Engineering & Technology");
        assertThat(p.location()).isEqualTo("Patiala");
        assertThat(p.confidence()).isGreaterThan(0.8);
    }

    @Test
    @DisplayName("recognises no-brokerage phrasing")
    void detectsNoBrokerage() {
        ParsedListing p = aiService.parseBrokerMessage("1BHK flat in Urban Estate, rent Rs 9,500. No brokerage. Fridge and sofa available.");
        assertThat(p.brokerage()).isZero();
        assertThat(p.price()).isEqualTo(9500L);
        assertThat(p.bhk()).isEqualTo("1BHK");
    }

    @Test
    @DisplayName("detects PG listings and mess amenities")
    void detectsPg() {
        ParsedListing p = aiService.parseBrokerMessage("Boys PG near Chitkara University, 6500 per month including mess and wifi, 3 meals. CCTV installed.");
        assertThat(p.listingType()).isEqualTo("PG");
        assertThat(p.price()).isEqualTo(6500L);
        assertThat(p.amenities()).contains("Mess", "WiFi", "CCTV");
        assertThat(p.colleges()).contains("Chitkara University");
    }

    @Test
    @DisplayName("never invents a price when none is present")
    void handlesMissingPrice() {
        ParsedListing p = aiService.parseBrokerMessage("Spacious room available near campus, contact owner for details.");
        assertThat(p.price()).isZero();
        assertThat(p.confidence()).isLessThan(0.8);
    }

    @Test
    @DisplayName("'bathroom' is not parsed as a standalone room listing")
    void bathroomIsNotRoom() {
        ParsedListing p = aiService.parseBrokerMessage("2BHK flat, 2 bathroom, kitchen, rent 12000");
        assertThat(p.listingType()).isEqualTo("FLAT");
    }
}
