package com.flatecom.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.flatecom.dto.Dtos.ParsedListing;
import com.flatecom.model.College;
import com.flatecom.repository.CollegeRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * AI layer.
 *
 * Primary: DeepSeek chat completions (OpenAI-compatible, has a free tier).
 * Fallback: a deterministic rule-based extractor that runs with zero cost and zero
 * downtime. This means the product keeps working even if the AI provider is down or
 * the API key is not configured - important for a production system.
 */
@Service
public class AiService {

    private static final Logger log = LoggerFactory.getLogger(AiService.class);

    private final CollegeRepository collegeRepository;
    private final ObjectMapper mapper = new ObjectMapper();
    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(8)).build();

    @Value("${app.ai.deepseek.api-key:}")
    private String apiKey;
    @Value("${app.ai.deepseek.base-url}")
    private String baseUrl;
    @Value("${app.ai.deepseek.model}")
    private String model;

    private static final Map<String, String> AMENITY_KEYWORDS = new LinkedHashMap<>();
    static {
        AMENITY_KEYWORDS.put("sofa", "Sofa");
        AMENITY_KEYWORDS.put("fridge", "Fridge");
        AMENITY_KEYWORDS.put("refrigerator", "Fridge");
        AMENITY_KEYWORDS.put("ac", "AC");
        AMENITY_KEYWORDS.put("air condition", "AC");
        AMENITY_KEYWORDS.put("wifi", "WiFi");
        AMENITY_KEYWORDS.put("wi-fi", "WiFi");
        AMENITY_KEYWORDS.put("washing machine", "WashingMachine");
        AMENITY_KEYWORDS.put("washingmachine", "WashingMachine");
        AMENITY_KEYWORDS.put("bed", "Bed");
        AMENITY_KEYWORDS.put("almirah", "Almirah");
        AMENITY_KEYWORDS.put("wardrobe", "Wardrobe");
        AMENITY_KEYWORDS.put("parking", "Parking");
        AMENITY_KEYWORDS.put("geyser", "Geyser");
        AMENITY_KEYWORDS.put("water cooler", "WaterCooler");
        AMENITY_KEYWORDS.put("ro ", "ROWater");
        AMENITY_KEYWORDS.put("power backup", "PowerBackup");
        AMENITY_KEYWORDS.put("inverter", "PowerBackup");
        AMENITY_KEYWORDS.put("kitchen", "Kitchen");
        AMENITY_KEYWORDS.put("mess", "Mess");
        AMENITY_KEYWORDS.put("balcony", "Balcony");
        AMENITY_KEYWORDS.put("lift", "Lift");
        AMENITY_KEYWORDS.put("cctv", "CCTV");
        AMENITY_KEYWORDS.put("study table", "StudyTable");
        AMENITY_KEYWORDS.put("table", "StudyTable");
    }

    public AiService(CollegeRepository collegeRepository) {
        this.collegeRepository = collegeRepository;
    }

    // ---------------------------------------------------------------------
    // 1. Parse a broker's WhatsApp/Telegram style message into structured data
    // ---------------------------------------------------------------------
    public ParsedListing parseBrokerMessage(String message) {
        String clean = message == null ? "" : message.trim();
        if (clean.isEmpty()) {
            return new ParsedListing("Untitled listing", "FLAT", null, 0L, 0L, "",
                    null, null, null, null, List.of(), List.of(), "", "", 0.0);
        }
        ParsedListing aiResult = tryDeepSeekParse(clean);
        if (aiResult != null) {
            return aiResult;
        }
        return heuristicParse(clean);
    }

    private ParsedListing tryDeepSeekParse(String message) {
        if (apiKey == null || apiKey.isBlank()) return null;
        try {
            List<College> colleges = collegeRepository.findAll();
            StringBuilder collegeList = new StringBuilder();
            for (College c : colleges) collegeList.append(c.getName()).append(" | ").append(c.getShortCode()).append("; ");

            String system = """
                    You extract structured real-estate listing data from informal Indian broker messages.
                    Known colleges: %s
                    Return ONLY valid JSON with keys:
                    title, listingType(FLAT|PG|ROOM), bhk(1BHK|2BHK|3BHK|Studio or null), price(integer INR/month),
                    brokerage(integer INR, 0 if none), location(string), rooms(int|null), bathrooms(int|null),
                    kitchen(bool|null), furnished(bool|null), amenities(array of strings from
                    [Sofa,Fridge,AC,WiFi,WashingMachine,Bed,Wardrobe,Parking,Geyser,Kitchen,Mess,Balcony,Lift,CCTV,StudyTable,PowerBackup,ROWater]),
                    colleges(array of matched college names), description(1-2 sentences), confidence(0..1 float).
                    Never invent a price. Use null when unknown.
                    """.formatted(collegeList);

            Map<String, Object> payload = Map.of(
                    "model", model,
                    "temperature", 0.1,
                    "response_format", Map.of("type", "json_object"),
                    "messages", List.of(
                            Map.of("role", "system", "content", system),
                            Map.of("role", "user", "content", message)));

            HttpRequest req = HttpRequest.newBuilder(URI.create(baseUrl))
                    .timeout(Duration.ofSeconds(20))
                    .header("Content-Type", "application/json")
                    .header("Authorization", "Bearer " + apiKey)
                    .POST(HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(payload)))
                    .build();

            HttpResponse<String> res = http.send(req, HttpResponse.BodyHandlers.ofString());
            if (res.statusCode() != 200) {
                log.warn("DeepSeek returned {} - falling back to heuristic parser", res.statusCode());
                return null;
            }
            JsonNode root = mapper.readTree(res.body());
            String content = root.path("choices").path(0).path("message").path("content").asText();
            JsonNode j = mapper.readTree(content);

            List<String> amenities = new ArrayList<>();
            j.path("amenities").forEach(a -> amenities.add(a.asText()));
            List<String> cols = new ArrayList<>();
            j.path("colleges").forEach(a -> cols.add(a.asText()));

            return new ParsedListing(
                    text(j, "title", "Untitled listing"),
                    text(j, "listingType", "FLAT"),
                    j.path("bhk").isNull() ? null : text(j, "bhk", null),
                    j.path("price").asLong(0),
                    j.path("brokerage").asLong(0),
                    text(j, "location", ""),
                    j.path("rooms").isNull() ? null : j.path("rooms").asInt(),
                    j.path("bathrooms").isNull() ? null : j.path("bathrooms").asInt(),
                    j.path("kitchen").isNull() ? null : j.path("kitchen").asBoolean(),
                    j.path("furnished").isNull() ? null : j.path("furnished").asBoolean(),
                    amenities, cols,
                    text(j, "description", ""),
                    "",
                    j.path("confidence").asDouble(0.9));
        } catch (Exception e) {
            log.warn("DeepSeek parse failed ({}). Using heuristic parser.", e.getMessage());
            return null;
        }
    }

    private String text(JsonNode n, String field, String def) {
        JsonNode v = n.path(field);
        return v.isMissingNode() || v.isNull() ? def : v.asText();
    }

    /** Deterministic, offline-safe extraction. Runs in <1ms. */
    private ParsedListing heuristicParse(String message) {
        String lower = message.toLowerCase(Locale.ROOT);

        // Price: first ₹/Rs/INR number, prefer 4-6 digit values
        Long price = null;
        Matcher pm = Pattern.compile("(?:₹|rs\\.?|inr)\\s*([0-9][0-9,]{2,7})", Pattern.CASE_INSENSITIVE).matcher(message);
        List<Long> prices = new ArrayList<>();
        while (pm.find()) {
            try { prices.add(Long.parseLong(pm.group(1).replace(",", ""))); } catch (Exception ignored) {}
        }
        if (prices.isEmpty()) {
            Matcher naked = Pattern.compile("\\b(\\d{4,6})\\b").matcher(message);
            while (naked.find()) {
                long v = Long.parseLong(naked.group(1));
                if (v >= 2000 && v <= 200000) prices.add(v);
            }
        }
        if (!prices.isEmpty()) price = Collections.min(prices);

        // Brokerage
        long brokerage = 0L;
        if (lower.contains("no brok") || lower.contains("without brok") || lower.contains("zero brok")) {
            brokerage = 0L;
        } else {
            Matcher bm = Pattern.compile("brok\\w*\\s*(?:rs\\.?|₹)?\\s*([0-9][0-9,]{2,6})").matcher(lower);
            if (bm.find()) brokerage = Long.parseLong(bm.group(1).replace(",", ""));
            else if (lower.contains("brok")) brokerage = price != null ? price / 2 : 0L;
        }

        // BHK / type
        String bhk = null;
        Matcher bm2 = Pattern.compile("(\\d)\\s*(?:bhk|rk|bedroom)").matcher(lower);
        if (bm2.find()) bhk = bm2.group(1) + "BHK";
        if (lower.contains("studio")) bhk = "Studio";

        String type = "FLAT";
        if (lower.contains(" pg ") || lower.startsWith("pg") || lower.contains("paying guest")
                || lower.contains("hostel")) {
            type = "PG";
        } else if (bhk == null && Pattern.compile("\\broom\\b").matcher(lower).find()) {
            // "room" but not "bathroom"/"bedroom"; and only when no BHK was mentioned
            type = "ROOM";
        }

        // Amenities
        List<String> amenities = new ArrayList<>();
        for (var e : AMENITY_KEYWORDS.entrySet()) {
            if (lower.contains(e.getKey()) && !amenities.contains(e.getValue())) amenities.add(e.getValue());
        }

        // Colleges
        List<String> colleges = new ArrayList<>();
        for (College c : collegeRepository.findAll()) {
            boolean nameHit = c.getName() != null && lower.contains(c.getName().toLowerCase(Locale.ROOT));
            boolean codeHit = c.getShortCode() != null && lower.contains(c.getShortCode().toLowerCase(Locale.ROOT));
            if (nameHit || codeHit) colleges.add(c.getName());
        }

        // Bathrooms
        Integer bathrooms = null;
        Matcher bath = Pattern.compile("(\\d)\\s*(?:bath|toilet|washroom)").matcher(lower);
        if (bath.find()) bathrooms = Integer.parseInt(bath.group(1));

        // Rooms
        Integer rooms = null;
        Matcher rm = Pattern.compile("(\\d)\\s*(?:room|bed room|bedroom)").matcher(lower);
        if (rm.find()) rooms = Integer.parseInt(rm.group(1));
        else if (bhk != null && bhk.length() == 4) rooms = Integer.parseInt(bhk.substring(0, 1));

        boolean furnished = lower.contains("furnish");
        boolean kitchen = lower.contains("kitchen") || amenities.contains("Kitchen");

        // Location: look for known Punjab/Tricity areas + "near X"
        String location = "";
        String[] known = {"patiala", "thapar", "zirakpur", "mohali", "chandigarh", "ambala", "bathinda",
                "ludhiana", "jalandhar", "amritsar", "panchkula", "sector", "urban estate", "model town",
                "leela bhawan", "sirhind", "rajpura"};
        for (String k : known) {
            if (lower.contains(k)) { location = capitalize(k); break; }
        }
        if (location.isEmpty()) {
            Matcher near = Pattern.compile("(?:near|opposite|opp\\.?|behind)\\s+([a-z0-9 ]{3,30})").matcher(lower);
            if (near.find()) location = capitalize(near.group(1).trim());
        }
        if (location.isEmpty()) location = "Punjab";

        String title = (bhk != null ? bhk + " " : "") + type.substring(0, 1) + type.substring(1).toLowerCase()
                + " in " + location;

        String description = message.length() > 400 ? message.substring(0, 400) + "..." : message;

        double confidence = 0.55;
        if (price != null) confidence += 0.2;
        if (!colleges.isEmpty()) confidence += 0.15;
        if (bhk != null) confidence += 0.1;

        return new ParsedListing(title, type, bhk, price == null ? 0L : price, brokerage, location,
                rooms, bathrooms, kitchen, furnished, amenities, colleges, description, "",
                Math.min(0.99, confidence));
    }

    private String capitalize(String s) {
        if (s == null || s.isEmpty()) return s;
        return Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    // ---------------------------------------------------------------------
    // 2. Natural-language explanation of recommendations
    // ---------------------------------------------------------------------
    public String explainRecommendations(String college, Long budget, List<String> topTitles) {
        if (topTitles.isEmpty()) return "No listings matched your filters yet - try widening your budget.";
        if (apiKey != null && !apiKey.isBlank()) {
            try {
                String prompt = "A student of %s with budget Rs%d/month is looking at these rentals: %s. "
                        .formatted(college, budget == null ? 0 : budget, String.join(", ", topTitles))
                        + "Write 2 friendly sentences explaining why these top picks suit them. No markdown.";
                Map<String, Object> payload = Map.of(
                        "model", model, "temperature", 0.5,
                        "messages", List.of(Map.of("role", "user", "content", prompt)));
                HttpRequest req = HttpRequest.newBuilder(URI.create(baseUrl))
                        .timeout(Duration.ofSeconds(15))
                        .header("Content-Type", "application/json")
                        .header("Authorization", "Bearer " + apiKey)
                        .POST(HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(payload)))
                        .build();
                HttpResponse<String> res = http.send(req, HttpResponse.BodyHandlers.ofString());
                if (res.statusCode() == 200) {
                    JsonNode root = mapper.readTree(res.body());
                    return root.path("choices").path(0).path("message").path("content").asText().trim();
                }
            } catch (Exception e) {
                log.warn("AI explanation failed: {}", e.getMessage());
            }
        }
        return "Top picks are ranked by distance to %s, fit to your budget of Rs%s/month, and the amenities you marked as must-have. %s has the best overall match."
                .formatted(college, budget == null ? "any" : budget, topTitles.get(0));
    }

    // ---------------------------------------------------------------------
    // 3. AI tour script (used by the video-tour generator)
    // ---------------------------------------------------------------------
    public List<String> generateTourCaptions(String title, String bhk, String location,
                                             List<String> amenities, int frameCount) {
        List<String> captions = new ArrayList<>();
        captions.add(title);
        if (bhk != null) captions.add(bhk + " · " + location);
        int idx = 0;
        for (String a : amenities) {
            if (captions.size() >= frameCount) break;
            captions.add(a + " included");
            idx++;
        }
        while (captions.size() < frameCount) {
            captions.add("Walk in today · " + location);
        }
        return captions.subList(0, frameCount);
    }
}
