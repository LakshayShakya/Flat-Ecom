package com.flatecom.config;

import com.flatecom.model.*;
import com.flatecom.repository.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Seeds a realistic demo dataset (Punjab / Tricity colleges and brokers) so the app is
 * immediately explorable. Runs only when the DB is empty. Disable with profile "prod".
 */
@Component
@Profile("!prod")
public class DataSeeder implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DataSeeder.class);

    private final CollegeRepository collegeRepository;
    private final UserRepository userRepository;
    private final ListingRepository listingRepository;
    private final RoommatePostRepository roommateRepository;

    public DataSeeder(CollegeRepository collegeRepository, UserRepository userRepository,
                      ListingRepository listingRepository, RoommatePostRepository roommateRepository) {
        this.collegeRepository = collegeRepository;
        this.userRepository = userRepository;
        this.listingRepository = listingRepository;
        this.roommateRepository = roommateRepository;
    }

    @Override
    public void run(String... args) {
        if (collegeRepository.count() > 0) {
            log.info("Seed data already present - skipping");
            return;
        }

        List<College> colleges = collegeRepository.saveAll(List.of(
                College.builder().name("Thapar Institute of Engineering & Technology").shortCode("TIET")
                        .location("Patiala, Punjab").latitude(30.3540).longitude(76.3680).build(),
                College.builder().name("Punjabi University").shortCode("PUP")
                        .location("Patiala, Punjab").latitude(30.3670).longitude(76.4500).build(),
                College.builder().name("Chitkara University").shortCode("CHITKARA")
                        .location("Rajpura, Punjab").latitude(30.5170).longitude(76.6590).build(),
                College.builder().name("Thapar Polytechnic").shortCode("TPC")
                        .location("Patiala, Punjab").latitude(30.3300).longitude(76.3900).build(),
                College.builder().name("Panjab University").shortCode("PU")
                        .location("Chandigarh").latitude(30.7590).longitude(76.7750).build(),
                College.builder().name("PEC Chandigarh").shortCode("PEC")
                        .location("Chandigarh").latitude(30.7670).longitude(76.7960).build(),
                College.builder().name("Chandigarh University").shortCode("CU")
                        .location("Mohali, Punjab").latitude(30.7700).longitude(76.5760).build(),
                College.builder().name("Guru Nanak Dev University").shortCode("GNDU")
                        .location("Amritsar, Punjab").latitude(31.6350).longitude(74.8730).build()
        ));
        log.info("Seeded {} colleges", colleges.size());

        // -------- brokers / owners --------
        User raju = userRepository.save(User.builder().name("Rajinder Singh").phone("9876543210")
                .role("BROKER").verified(true).build());
        User neha = userRepository.save(User.builder().name("Neha Verma").phone("9812345678")
                .role("BROKER").verified(true).build());
        User harpreet = userRepository.save(User.builder().name("Harpreet Kaur").phone("9501012345")
                .role("OWNER").verified(true).build());
        User amit = userRepository.save(User.builder().name("Amit Bansal").phone("9765432109")
                .role("BROKER").verified(true).build());

        String tiet = "Thapar Institute of Engineering & Technology";
        String pup = "Punjabi University";
        String chitkara = "Chitkara University";
        String poc = "Thapar Polytechnic";
        String pu = "Panjab University";
        String cu = "Chandigarh University";

        List<Listing> listings = new ArrayList<>();

        listings.add(base("1BHK Flat · Urban Estate Phase 1", "FLAT", "1BHK", 9500L, 0L,
                "Urban Estate Phase 1, Patiala", 30.3580, 76.3720,
                "Freshly painted 1BHK on the 2nd floor, 5 minutes from Thapar gate. Ideal for 2 students sharing. Covered parking and 24x7 water.",
                2, 1, true, true, "Sofa,Fridge,WiFi,Kitchen,Bed,Wardrobe,Parking,Geyser",
                List.of(tiet, poc), imgs(1, 2, 3), raju, 8));

        listings.add(base("2BHK Flat · Model Town", "FLAT", "2BHK", 16000L, 10000L,
                "Model Town, Patiala", 30.3390, 76.3870,
                "Spacious 2BHK in a quiet lane of Model Town. Comes fully furnished with sofa set, fridge, washing machine and two ACs. Walkable to markets and bus stop.",
                4, 2, true, true, "Sofa,Fridge,AC,WiFi,WashingMachine,Kitchen,Balcony,Parking,Geyser",
                List.of(tiet, pup), imgs(1, 6, 3), neha, 15));

        listings.add(base("Boys PG · Single Room", "PG", null, 6500L, 0L,
                "Near Thapar, Patiala", 30.3510, 76.3650,
                "Boys PG with 2 meals included, RO water, laundry twice a week and power backup. 200m from campus main gate. Single occupancy room with study table and almirah.",
                1, 1, false, true, "Bed,Wardrobe,StudyTable,WiFi,ROWater,PowerBackup,Mess,CCTV",
                List.of(tiet), imgs(4), amit, 31));

        listings.add(base("Girls PG · Sharing Room", "PG", null, 5500L, 0L,
                "Sector 12, Patiala", 30.3470, 76.3790,
                "Safe girls PG with warden, CCTV, biometric entry, home-cooked food. 4-bed sharing and 2-bed sharing options available. Wi-Fi and RO on every floor.",
                2, 1, false, true, "Bed,Wardrobe,WiFi,ROWater,Mess,CCTV,PowerBackup",
                List.of(tiet, pup), imgs(4, 3), harpreet, 22));

        listings.add(base("1BHK Studio · Rajpura Road", "FLAT", "Studio", 7000L, 0L,
                "Rajpura Road, Patiala", 30.3170, 76.4010,
                "Compact studio unit with kitchenette and attached bathroom. Perfect for a single student or working professional. No brokerage, direct owner.",
                1, 1, true, true, "Bed,Kitchen,WiFi,Geyser,Parking",
                List.of(tiet, chitkara), imgs(1, 2), harpreet, 11));

        listings.add(base("Room · Zirakpur Near Chitkara", "ROOM", null, 6000L, 0L,
                "Zirakpur, Punjab", 30.5060, 76.6480,
                "Single room with attached bathroom in a 3BHK flat. Kitchen and fridge shared with two other students. 10 minutes to Chitkara University.",
                1, 1, true, true, "Bed,Wardrobe,Fridge,Kitchen,WiFi,Parking",
                List.of(chitkara), imgs(3), raju, 6));

        listings.add(base("2BHK Flat · Mohali Sector 70", "FLAT", "2BHK", 18000L, 15000L,
                "Sector 70, Mohali", 30.7230, 76.7090,
                "Newly built 2BHK on 4th floor with lift. Semi-furnished, modular kitchen, 2 bathrooms. Good for 3-4 students sharing. IT park 10 min away.",
                4, 2, true, false, "Fridge,Kitchen,Lift,Parking,Geyser,PowerBackup",
                List.of(cu), imgs(1, 2, 6), neha, 4));

        listings.add(base("1BHK Flat · Sector 15 Chandigarh", "FLAT", "1BHK", 14000L, 14000L,
                "Sector 15, Chandigarh", 30.7560, 76.7840,
                "Well maintained 1BHK in Sector 15, 10 min walk to Panjab University north campus. Quiet street, dedicated power backup and lift.",
                2, 1, true, true, "Sofa,Fridge,WiFi,Kitchen,Lift,Geyser,Parking",
                List.of(pu), imgs(1, 3), amit, 19));

        listings.add(base("Room · Punjabi University Gate", "ROOM", null, 4500L, 0L,
                "Urban Estate Phase 2, Patiala", 30.3650, 76.4420,
                "Independent room on the first floor with separate entry and attached toilet. Shared kitchen available. 5 min from Punabi University main gate. No brokerage.",
                1, 1, true, false, "Bed,Kitchen,Parking",
                List.of(pup), imgs(3, 4), raju, 3));

        listings.add(base("2BHK Family Flat · Leela Bhawan", "FLAT", "2BHK", 13500L, 8000L,
                "Leela Bhawan, Patiala", 30.3410, 76.3980,
                "2BHK with balcony, geyser, fridge, sofa and beds. Water 24x7. Close to Leela Bhawan market and bus stand, 12 min to Thapar.",
                4, 2, true, true, "Sofa,Fridge,Bed,Balcony,Geyser,Kitchen,Parking",
                List.of(tiet, pup), imgs(1, 6, 2), harpreet, 9));

        listings.add(base("PG · Triple Sharing with Mess", "PG", null, 5000L, 0L,
                "Rajpura, Punjab", 30.5090, 76.6520,
                "Clean PG for boys with triple sharing, 3 meals, laundry, and WiFi. Big study hall on ground floor. Shuttle to Chitkara University available.",
                3, 1, false, true, "Bed,Wardrobe,WiFi,Mess,StudyTable,CCTV",
                List.of(chitkara), imgs(4), amit, 14));

        listings.add(base("Studio Flat · Amritsar GNDU Area", "FLAT", "Studio", 8500L, 0L,
                "GNDU Area, Amritsar", 31.6280, 74.8690,
                "Neat studio flat, fully tiled, with kitchen counter and wardrobe. Walking distance from GNDU east campus. Ideal for one student.",
                1, 1, true, true, "Fridge,Kitchen,Wardrobe,Geyser,WiFi",
                List.of("Guru Nanak Dev University"), imgs(1, 3), neha, 7));

        // a few marked sold -> populates the broker leaderboard
        for (int i = 0; i < listings.size(); i++) {
            Listing l = listings.get(i);
            l.setCreatedAt(LocalDateTime.now().minusDays(20 - i));
            if (i == 1 || i == 4 || i == 9) l.setSold(true);
        }
        listingRepository.saveAll(listings);
        log.info("Seeded {} listings", listings.size());

        // one listing already has its AI video tour paid for, to demo the player
        Listing tourDemo = listings.get(0);
        tourDemo.setHasVideoTour(true);
        tourDemo.setVideoUrl("/tour/" + tourDemo.getId());
        listingRepository.save(tourDemo);

        // -------- roommate posts --------
        User student1 = userRepository.save(User.builder().name("Aditya Sharma").phone("9988776655")
                .role("STUDENT").verified(true).build());
        User student2 = userRepository.save(User.builder().name("Simran Kaur").phone("9871234560")
                .role("STUDENT").verified(true).build());

        roommateRepository.saveAll(List.of(
                RoommatePost.builder().userId(student1.getId())
                        .title("2BHK near Thapar — need 1 more flatmate")
                        .description("I have a 2BHK booked in Model Town from January. Rent 16,000 split 3 ways (~5,300 each + electricity). I'm a 3rd year ENC student, veg, non-smoker. Looking for one more male flatmate.")
                        .college("Thapar Institute of Engineering & Technology")
                        .location("Model Town, Patiala").budget(5300L).roommatesNeeded(1)
                        .contactPhone("9988776655").build(),
                RoommatePost.builder().userId(student2.getId())
                        .title("Girls flat in Sector 15 — sharing available")
                        .description("We are 2 girls in a 2BHK in Sector 15, Chandigarh, both PU students. One bed vacant in the second room. Rent 14,000 total, roughly 4,700 each. Curfew-free society, lift, parking.")
                        .college("Panjab University")
                        .location("Sector 15, Chandigarh").budget(4700L).roommatesNeeded(1)
                        .contactPhone("9871234560").build(),
                RoommatePost.builder().userId(student1.getId())
                        .title("Need roommate — walking distance to Thapar gate")
                        .description("Have a 1BHK in Urban Estate Phase 1 with a spare bed. 9,500 rent, split 2 ways = 4,750 each. Already have sofa, fridge and WiFi installed. Move in anytime.")
                        .college("Thapar Institute of Engineering & Technology")
                        .location("Urban Estate Phase 1, Patiala").budget(4750L).roommatesNeeded(1)
                        .contactPhone("9988776655").build()
        ));
        log.info("Seeded roommate posts");
        log.info("Demo data ready. Broker logins (dev OTP flow): 9876543210, 9812345678, 9501012345");
    }

    private List<String> imgs(int... n) {
        List<String> urls = new ArrayList<>();
        for (int i : n) urls.add("/images/flat-" + i + ".jpg");
        return urls;
    }

    private Listing base(String title, String type, String bhk, Long price, Long brokerage, String location,
                         Double lat, Double lng, String desc, Integer rooms, Integer baths, Boolean kitchen,
                         Boolean furnished, String amenities, List<String> colleges, List<String> images,
                         User broker, long views) {
        return Listing.builder()
                .title(title).listingType(type).bhk(bhk).price(price).brokerage(brokerage)
                .location(location).latitude(lat).longitude(lng).description(desc)
                .rooms(rooms).bathrooms(baths).kitchen(kitchen).furnished(furnished)
                .amenities(amenities).colleges(new ArrayList<>(colleges))
                .images(new ArrayList<>(images)).brokerId(broker.getId())
                .brokerName(broker.getName()).brokerPhone(broker.getPhone())
                .views(views).sold(false).hasVideoTour(false).build();
    }
}
