package com.flatecom;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * End-to-end API contract test: registration -> listing -> search -> sold toggle ->
 * leaderboard -> payment -> contact unlock -> chat gating -> AI endpoints.
 */
@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "app.jwt.secret=testSecretKeyForUnitTestsThatIsDefinitelyLongEnough123",
        "app.otp.expose-dev-code=true"
})
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class ApiIntegrationTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;

    private static final String PHONE = "9811122233";
    private static String token;
    private static long listingId;

    private String auth() { return "Bearer " + token; }

    @Test
    @Order(1)
    @DisplayName("public catalogue endpoints work without auth")
    void publicEndpoints() throws Exception {
        mvc.perform(get("/api/stats")).andExpect(status().isOk())
                .andExpect(jsonPath("$.totalListings").isNumber());
        mvc.perform(get("/api/colleges")).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(6 + 2));
        mvc.perform(get("/api/listings?size=5")).andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(5));
        mvc.perform(get("/api/brokers/leaderboard")).andExpect(status().isOk());
        mvc.perform(get("/api/roommates")).andExpect(status().isOk());
    }

    @Test
    @Order(2)
    @DisplayName("protected endpoints reject anonymous callers")
    void protectedEndpoints() throws Exception {
        mvc.perform(post("/api/listings").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/auth/me")).andExpect(status().isForbidden());
        mvc.perform(get("/api/chat/1")).andExpect(status().isForbidden());
    }

    @Test
    @Order(3)
    @DisplayName("OTP flow issues a JWT and verifies the user")
    void otpFlow() throws Exception {
        MvcResult sent = mvc.perform(post("/api/auth/send-otp")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"phone\":\"" + PHONE + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.devOtp").exists())
                .andReturn();
        String otp = json.readTree(sent.getResponse().getContentAsString()).get("devOtp").asText();

        // wrong OTP is rejected
        mvc.perform(post("/api/auth/verify-otp").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"phone\":\"" + PHONE + "\",\"otp\":\"000000\"}"))
                .andExpect(status().isBadRequest());

        MvcResult verified = mvc.perform(post("/api/auth/verify-otp").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"phone\":\"" + PHONE + "\",\"otp\":\"" + otp + "\",\"name\":\"Aman Broker\",\"role\":\"BROKER\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").exists())
                .andExpect(jsonPath("$.user.role").value("BROKER"))
                .andReturn();
        token = json.readTree(verified.getResponse().getContentAsString()).get("token").asText();

        mvc.perform(get("/api/auth/me").header("Authorization", auth()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.phone").value(PHONE));
    }

    @Test
    @Order(4)
    @DisplayName("invalid phone numbers are rejected")
    void otpValidation() throws Exception {
        mvc.perform(post("/api/auth/send-otp").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"phone\":\"12345\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @Order(5)
    @DisplayName("Aadhaar is masked to last 4 digits only")
    void aadhaarMasking() throws Exception {
        mvc.perform(post("/api/auth/send-otp").contentType(MediaType.APPLICATION_JSON)
                .content("{\"phone\":\"9811122244\"}"));
        MvcResult r = mvc.perform(post("/api/auth/verify-otp").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"phone\":\"9811122244\",\"otp\":\"" + latestOtp("9811122244") + "\",\"aadhaar\":\"123456789012\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.aadhaarMasked").value("XXXX-XXXX-9012"))
                .andReturn();
        assertThat(r.getResponse().getContentAsString()).doesNotContain("123456789012");
    }

    @Test
    @Order(6)
    @DisplayName("broker can publish a listing, which then appears in search")
    void createListing() throws Exception {
        String body = """
                {"title":"Test 2BHK near TIET","listingType":"FLAT","bhk":"2BHK","price":12000,
                 "brokerage":0,"location":"Urban Estate Phase 1, Patiala","latitude":30.3550,"longitude":76.3690,
                 "description":"Unit test listing","rooms":3,"bathrooms":2,"kitchen":true,"furnished":true,
                 "amenities":["Fridge","WiFi","Sofa"],"colleges":["Thapar Institute of Engineering & Technology"],
                 "images":["/images/flat-1.jpg","/images/flat-2.jpg"]}
                """;
        MvcResult res = mvc.perform(post("/api/listings").header("Authorization", auth())
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").exists())
                .andExpect(jsonPath("$.brokerPhone").value(org.hamcrest.Matchers.containsString("XXXX")))
                .andReturn();
        JsonNode node = json.readTree(res.getResponse().getContentAsString());
        listingId = node.get("id").asLong();

        mvc.perform(get("/api/listings?college=Thapar Institute of Engineering & Technology&size=50"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[?(@.id == " + listingId + ")]").exists());
    }

    @Test
    @Order(7)
    @DisplayName("sold toggle updates state and the leaderboard score")
    void soldToggleAndLeaderboard() throws Exception {
        mvc.perform(get("/api/brokers/me/stats").header("Authorization", auth()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activeListings").value(1))
                .andExpect(jsonPath("$.flatsSold").value(0));

        mvc.perform(patch("/api/listings/" + listingId + "/sold").header("Authorization", auth())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"sold\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sold").value(true));

        mvc.perform(get("/api/brokers/me/stats").header("Authorization", auth()))
                .andExpect(jsonPath("$.flatsSold").value(1));

        // sold listings disappear from public search
        mvc.perform(get("/api/listings?size=50"))
                .andExpect(jsonPath("$.content[?(@.id == " + listingId + ")]").doesNotExist());

        // ...but the broker can mark it unsold again
        mvc.perform(patch("/api/listings/" + listingId + "/sold").header("Authorization", auth())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"sold\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sold").value(false));
    }

    @Test
    @Order(8)
    @DisplayName("chat is blocked until contacts are unlocked, then allowed")
    void chatGating() throws Exception {
        mvc.perform(post("/api/chat").header("Authorization", auth())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"listingId\":1,\"message\":\"hi\"}"))
                .andExpect(status().isPaymentRequired());

        // unlock via sandbox payment
        MvcResult order = mvc.perform(post("/api/payments/create-order").header("Authorization", auth())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"type\":\"CONTACT_UNLOCK\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.amount").value(4900))
                .andExpect(jsonPath("$.mockPaymentId").exists())
                .andReturn();
        JsonNode o = json.readTree(order.getResponse().getContentAsString());

        mvc.perform(post("/api/payments/verify").header("Authorization", auth())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"orderId\":\"" + o.get("orderId").asText()
                                + "\",\"razorpayPaymentId\":\"" + o.get("mockPaymentId").asText()
                                + "\",\"signature\":\"sandbox\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"));

        mvc.perform(get("/api/auth/me").header("Authorization", auth()))
                .andExpect(jsonPath("$.contactUnlocked").value(true));

        mvc.perform(post("/api/chat").header("Authorization", auth())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"listingId\":1,\"message\":\"Is this still available?\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Is this still available?"));
    }

    @Test
    @Order(9)
    @DisplayName("unlocked phone numbers are returned in full")
    void contactUnlockedShowsPhone() throws Exception {
        mvc.perform(get("/api/listings/" + listingId).header("Authorization", auth()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contactUnlocked").value(true))
                .andExpect(jsonPath("$.brokerPhone").value(PHONE));
    }

    @Test
    @Order(10)
    @DisplayName("AI endpoints: message parsing, recommendations, tour entitlement")
    void aiEndpoints() throws Exception {
        mvc.perform(post("/api/ai/parse-message").header("Authorization", auth())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"message\":\"3BHK flat near Punjabi University, rent Rs 18,000, brokerage 9000, 2 bathroom, AC, fridge\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.price").value(18000))
                .andExpect(jsonPath("$.bhk").value("3BHK"))
                .andExpect(jsonPath("$.amenities").isArray());

        mvc.perform(post("/api/ai/recommend").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"college\":\"Thapar Institute of Engineering & Technology\",\"budget\":15000}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items").isArray())
                .andExpect(jsonPath("$.explanation").exists());

        // tour requires the Rs 40 add-on
        mvc.perform(get("/api/ai/tour/" + listingId)).andExpect(status().isPaymentRequired());
    }

    @Test
    @Order(11)
    @DisplayName("broker can buy the video tour add-on and the manifest is generated")
    void videoTourPurchase() throws Exception {
        MvcResult order = mvc.perform(post("/api/payments/create-order").header("Authorization", auth())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"type\":\"LISTING_VIDEO\",\"listingId\":" + listingId + "}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.amount").value(4000))
                .andReturn();
        JsonNode o = json.readTree(order.getResponse().getContentAsString());

        mvc.perform(post("/api/payments/verify").header("Authorization", auth())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"orderId\":\"" + o.get("orderId").asText()
                                + "\",\"razorpayPaymentId\":\"" + o.get("mockPaymentId").asText()
                                + "\",\"signature\":\"sandbox\"}"))
                .andExpect(status().isOk());

        mvc.perform(get("/api/ai/tour/" + listingId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.frames.length()").value(2))
                .andExpect(jsonPath("$.totalDurationMs").isNumber());
    }

    @Test
    @Order(12)
    @DisplayName("roommate posts can be created by a logged-in user")
    void roommatePost() throws Exception {
        mvc.perform(post("/api/roommates").header("Authorization", auth())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Need 1 flatmate\",\"description\":\"2BHK split 3 ways\",\"college\":\"Punjabi University\",\"budget\":5000,\"roommatesNeeded\":1,\"contactPhone\":\"9811122233\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("Need 1 flatmate"));
        mvc.perform(get("/api/roommates?college=Punjabi University"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(org.hamcrest.Matchers.greaterThanOrEqualTo(1)));
    }

    private String latestOtp(String phone) throws Exception {
        // dev-mode OTP is deterministic per request; re-request and read it back
        MvcResult sent = mvc.perform(post("/api/auth/send-otp").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"phone\":\"" + phone + "\"}"))
                .andExpect(status().isOk()).andReturn();
        return json.readTree(sent.getResponse().getContentAsString()).get("devOtp").asText();
    }
}
