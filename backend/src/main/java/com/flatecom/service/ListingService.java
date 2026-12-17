package com.flatecom.service;

import com.flatecom.dto.Dtos.*;
import com.flatecom.model.College;
import com.flatecom.model.Listing;
import com.flatecom.model.User;
import com.flatecom.repository.*;
import com.flatecom.util.GlobalExceptionHandler.ApiException;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

@Service
public class ListingService {

    private final ListingRepository listingRepository;
    private final CollegeRepository collegeRepository;
    private final UserRepository userRepository;
    private final PaymentRepository paymentRepository;

    public ListingService(ListingRepository listingRepository, CollegeRepository collegeRepository,
                          UserRepository userRepository, PaymentRepository paymentRepository) {
        this.listingRepository = listingRepository;
        this.collegeRepository = collegeRepository;
        this.userRepository = userRepository;
        this.paymentRepository = paymentRepository;
    }

    // ---------------------------------------------------------------- create
    @Transactional
    @CacheEvict(value = {"listings", "stats"}, allEntries = true)
    public ListingResponse create(ListingRequest req, Long userId) {
        User broker = userRepository.findById(userId).orElseThrow(() ->
                new ApiException("User not found", HttpStatus.NOT_FOUND));

        boolean paidPictures = paymentRepository.existsByUserIdAndTypeAndStatusAndListingId(
                userId, "LISTING_PICTURES", "COMPLETED", null);

        List<String> images = req.images() == null ? new ArrayList<>() : new ArrayList<>(req.images());
        if (images.size() > 2 && !paidPictures) {
            throw new ApiException("Free listings allow 2 photos. Pay Rs 20 to upload up to 10 photos.",
                    HttpStatus.PAYMENT_REQUIRED);
        }
        if (images.size() > 10) images = images.subList(0, 10);

        Listing listing = Listing.builder()
                .title(req.title())
                .listingType(req.listingType().toUpperCase())
                .bhk(req.bhk())
                .price(req.price())
                .brokerage(req.brokerage() == null ? 0L : req.brokerage())
                .location(req.location())
                .latitude(req.latitude())
                .longitude(req.longitude())
                .description(req.description())
                .rooms(req.rooms())
                .bathrooms(req.bathrooms())
                .kitchen(req.kitchen())
                .furnished(req.furnished())
                .amenities(req.amenities() == null ? "" : String.join(",", req.amenities()))
                .colleges(req.colleges() == null ? new ArrayList<>() : req.colleges())
                .images(images)
                .brokerId(userId)
                .brokerName(broker.getName())
                .brokerPhone(broker.getPhone())
                .build();

        return toDto(listingRepository.save(listing), null, null);
    }

    // ---------------------------------------------------------------- search
    @Cacheable(value = "listings", key = "#req.toString()")
    public PageResponse<ListingResponse> search(ListingSearchRequest req, Long viewerId) {
        int page = Math.max(0, req.page());
        int size = Math.min(50, Math.max(1, req.size() == 0 ? 12 : req.size()));

        Specification<Listing> spec = (root, query, cb) -> {
            List<jakarta.persistence.criteria.Predicate> ps = new ArrayList<>();
            ps.add(cb.isFalse(root.get("sold")));
            if (req.college() != null && !req.college().isBlank()) {
                ps.add(cb.like(cb.lower(root.join("colleges", jakarta.persistence.criteria.JoinType.LEFT)),
                        "%" + req.college().toLowerCase() + "%"));
            }
            if (req.location() != null && !req.location().isBlank()) {
                ps.add(cb.like(cb.lower(root.get("location")), "%" + req.location().toLowerCase() + "%"));
            }
            if (req.listingType() != null && !req.listingType().isBlank()) {
                ps.add(cb.equal(root.get("listingType"), req.listingType().toUpperCase()));
            }
            if (req.bhk() != null && !req.bhk().isBlank()) {
                ps.add(cb.equal(root.get("bhk"), req.bhk()));
            }
            if (req.minPrice() != null) ps.add(cb.ge(root.get("price"), req.minPrice()));
            if (req.maxPrice() != null) ps.add(cb.le(root.get("price"), req.maxPrice()));
            if (Boolean.TRUE.equals(req.noBrokerage())) {
                ps.add(cb.or(cb.equal(root.get("brokerage"), 0L), cb.isNull(root.get("brokerage"))));
            }
            if (Boolean.TRUE.equals(req.furnished())) ps.add(cb.isTrue(root.get("furnished")));
            if (req.amenities() != null) {
                for (String a : req.amenities()) {
                    if (a != null && !a.isBlank()) {
                        ps.add(cb.like(cb.lower(root.get("amenities")), "%" + a.toLowerCase() + "%"));
                    }
                }
            }
            return cb.and(ps.toArray(new jakarta.persistence.criteria.Predicate[0]));
        };

        Sort sort = switch (req.sortBy() == null ? "relevance" : req.sortBy()) {
            case "price_asc" -> Sort.by(Sort.Direction.ASC, "price");
            case "price_desc" -> Sort.by(Sort.Direction.DESC, "price");
            case "newest" -> Sort.by(Sort.Direction.DESC, "createdAt");
            default -> Sort.by(Sort.Direction.DESC, "createdAt");
        };

        Page<Listing> result = listingRepository.findAll(spec, PageRequest.of(page, size, sort));

        College collegeObj = req.college() == null ? null : collegeRepository.findByNameIgnoreCase(req.college()).orElse(null);
        boolean unlocked = isUnlocked(viewerId);

        List<ListingResponse> content = result.getContent().stream()
                .map(l -> toDto(l, collegeObj, unlocked))
                .toList();

        return new PageResponse<>(content, result.getNumber(), result.getSize(),
                result.getTotalElements(), result.getTotalPages());
    }

    // ---------------------------------------------------------------- get one
    @Transactional
    public ListingResponse getOne(Long id, Long viewerId) {
        Listing l = listingRepository.findById(id).orElseThrow(() ->
                new ApiException("Listing not found", HttpStatus.NOT_FOUND));
        listingRepository.incrementViews(id);
        return toDto(l, null, isUnlocked(viewerId));
    }

    @Cacheable(value = "listings", key = "'featured'")
    public List<ListingResponse> featured() {
        return listingRepository.findTop12BySoldFalseOrderByCreatedAtDesc().stream()
                .map(l -> toDto(l, null, false)).toList();
    }

    @CacheEvict(value = {"listings", "stats"}, allEntries = true)
    public void evictCache() { /* invoked after writes */ }

    // ---------------------------------------------------------------- mark sold
    @Transactional
    @CacheEvict(value = {"listings", "stats", "leaderboard"}, allEntries = true)
    public ListingResponse markSold(Long listingId, Long brokerId, boolean sold) {
        Listing l = listingRepository.findById(listingId).orElseThrow(() ->
                new ApiException("Listing not found", HttpStatus.NOT_FOUND));
        if (!l.getBrokerId().equals(brokerId)) {
            throw new ApiException("You can only update your own listings.", HttpStatus.FORBIDDEN);
        }
        l.setSold(sold);
        return toDto(listingRepository.save(l), null, true);
    }

    @Transactional
    public void delete(Long listingId, Long userId) {
        Listing l = listingRepository.findById(listingId).orElseThrow(() ->
                new ApiException("Listing not found", HttpStatus.NOT_FOUND));
        if (!l.getBrokerId().equals(userId)) {
            throw new ApiException("You can only delete your own listings.", HttpStatus.FORBIDDEN);
        }
        listingRepository.delete(l);
    }

    public List<ListingResponse> mine(Long brokerId) {
        return listingRepository.findByBrokerIdAndSoldFalse(brokerId).stream()
                .map(l -> toDto(l, null, true)).toList();
    }

    // ---------------------------------------------------------------- leaderboard
    @Cacheable(value = "leaderboard")
    public List<BrokerLeaderboardEntry> leaderboard() {
        // Score = 10 per sold flat + small weight for active inventory (max 20)
        Map<Long, long[]> agg = new HashMap<>();
        for (Listing l : listingRepository.findAll()) {
            long[] row = agg.computeIfAbsent(l.getBrokerId(), k -> new long[2]);
            if (Boolean.TRUE.equals(l.getSold())) row[0]++;
            else row[1]++;
        }
        List<BrokerLeaderboardEntry> entries = new ArrayList<>();
        agg.forEach((brokerId, row) -> {
            User u = userRepository.findById(brokerId).orElse(null);
            long score = row[0] * 10 + Math.min(20, row[1] * 2);
            entries.add(new BrokerLeaderboardEntry(0, brokerId,
                    u != null ? u.getName() : "Broker " + brokerId, row[0], row[1], score));
        });
        entries.sort(Comparator.comparingLong(BrokerLeaderboardEntry::score).reversed()
                .thenComparing(BrokerLeaderboardEntry::flatsSold, Comparator.reverseOrder()));
        List<BrokerLeaderboardEntry> ranked = new ArrayList<>();
        for (int i = 0; i < entries.size(); i++) {
            BrokerLeaderboardEntry e = entries.get(i);
            ranked.add(new BrokerLeaderboardEntry(i + 1, e.brokerId(), e.brokerName(),
                    e.flatsSold(), e.activeListings(), e.score()));
        }
        return ranked;
    }

    public BrokerStatsResponse brokerStats(Long brokerId) {
        User u = userRepository.findById(brokerId).orElseThrow(() ->
                new ApiException("Broker not found", HttpStatus.NOT_FOUND));
        long sold = listingRepository.countSoldByBroker(brokerId);
        long total = listingRepository.countTotalByBroker(brokerId);
        long active = total - sold;
        long score = sold * 10 + Math.min(20, active * 2);
        int rank = 0;
        for (BrokerLeaderboardEntry e : leaderboard()) {
            if (e.brokerId().equals(brokerId)) { rank = e.rank(); break; }
        }
        return new BrokerStatsResponse(brokerId, u.getName(), sold, active, total, score, rank, 0);
    }

    @Cacheable(value = "stats")
    public PublicStats stats() {
        long total = listingRepository.count();
        long sold = 0;
        for (Listing l : listingRepository.findAll()) if (Boolean.TRUE.equals(l.getSold())) sold++;
        long brokers = listingRepository.findAll().stream().map(Listing::getBrokerId).distinct().count();
        return new PublicStats(total, total - sold, 0, collegeRepository.count(), brokers);
    }

    public List<String> locations() {
        return listingRepository.findDistinctLocations();
    }

    // ---------------------------------------------------------------- mapping
    private boolean isUnlocked(Long viewerId) {
        if (viewerId == null) return false;
        return userRepository.findById(viewerId)
                .map(u -> Boolean.TRUE.equals(u.getContactUnlocked())).orElse(false);
    }

    public ListingResponse toDto(Listing l, College college, Boolean unlockedOverride) {
        boolean unlocked = unlockedOverride != null && unlockedOverride;
        String phone = null;
        if (unlocked && l.getBrokerPhone() != null && l.getBrokerPhone().length() == 10) {
            phone = l.getBrokerPhone();
        } else if (l.getBrokerPhone() != null && l.getBrokerPhone().length() == 10) {
            phone = l.getBrokerPhone().substring(0, 2) + "XXXXXX" + l.getBrokerPhone().substring(8);
        }

        Double distance = null;
        if (college != null && college.getLatitude() != null && l.getLatitude() != null) {
            distance = round(haversine(college.getLatitude(), college.getLongitude(), l.getLatitude(), l.getLongitude()));
        }

        return new ListingResponse(
                l.getId(), l.getTitle(), l.getListingType(), l.getBhk(), l.getPrice(), l.getBrokerage(),
                l.getLocation(), l.getLatitude(), l.getLongitude(), l.getDescription(),
                l.getRooms(), l.getBathrooms(), l.getKitchen(), l.getFurnished(),
                splitCsv(l.getAmenities()), new ArrayList<>(l.getColleges()), new ArrayList<>(l.getImages()),
                l.getVideoUrl(), l.getHasVideoTour(), l.getSold(), l.getBrokerId(), l.getBrokerName(),
                phone, unlocked, l.getViews(), l.getCreatedAt(), distance, null);
    }

    private List<String> splitCsv(String csv) {
        if (csv == null || csv.isBlank()) return new ArrayList<>();
        return new ArrayList<>(Arrays.asList(csv.split(",")));
    }

    public static double haversine(double lat1, double lon1, double lat2, double lon2) {
        double R = 6371;
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        return R * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
    }

    private double round(double v) { return Math.round(v * 10.0) / 10.0; }

    public long countActiveByBroker(Long brokerId) {
        return listingRepository.countTotalByBroker(brokerId) - listingRepository.countSoldByBroker(brokerId);
    }
}
