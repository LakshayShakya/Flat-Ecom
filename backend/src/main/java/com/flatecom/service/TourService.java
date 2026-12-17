package com.flatecom.service;

import com.flatecom.model.Listing;
import com.flatecom.repository.ListingRepository;
import com.flatecom.repository.PaymentRepository;
import com.flatecom.util.GlobalExceptionHandler.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

/**
 * AI video tour.
 *
 * We generate a "tour manifest" (frames + AI-written captions + Ken-Burns motion +
 * durations) instead of encoding an MP4 on the server. The client plays it as a real
 * video (canvas + requestAnimationFrame) and can export a .webm via MediaRecorder.
 *
 * Why: no per-listing server render cost, no ffmpeg fleet to run, works on every device,
 * and the tour stays in sync when the broker edits photos. Cost to broker: Rs 40.
 */
@Service
public class TourService {

    private final ListingRepository listingRepository;
    private final PaymentRepository paymentRepository;
    private final AiService aiService;

    public TourService(ListingRepository listingRepository, PaymentRepository paymentRepository,
                       AiService aiService) {
        this.listingRepository = listingRepository;
        this.paymentRepository = paymentRepository;
        this.aiService = aiService;
    }

    public record TourFrame(String imageUrl, String caption, int durationMs, String motion) {}

    public record TourManifest(Long listingId, String title, String location,
                               List<TourFrame> frames, int totalDurationMs, String music) {}

    @Transactional
    public TourManifest build(Long listingId, Long requesterId) {
        Listing l = listingRepository.findById(listingId).orElseThrow(() ->
                new ApiException("Listing not found", HttpStatus.NOT_FOUND));

        boolean entitled = Boolean.TRUE.equals(l.getHasVideoTour())
                || paymentRepository.existsByUserIdAndTypeAndStatusAndListingId(
                        l.getBrokerId(), "LISTING_VIDEO", "COMPLETED", listingId);
        if (!entitled) {
            throw new ApiException("AI video tour is a Rs 40 add-on for this listing.",
                    HttpStatus.PAYMENT_REQUIRED);
        }

        List<String> images = new ArrayList<>(l.getImages());
        if (images.isEmpty()) images.add("/images/placeholder-1.jpg");
        images = images.subList(0, Math.min(6, images.size()));

        List<String> captions = aiService.generateTourCaptions(l.getTitle(), l.getBhk(), l.getLocation(),
                l.getAmenities() == null ? List.of() : Arrays.asList(l.getAmenities().split(",")), images.size());

        String[] motions = {"zoom-in", "pan-right", "zoom-out", "pan-left", "zoom-in", "pan-right"};
        List<TourFrame> frames = new ArrayList<>();
        int total = 0;
        for (int i = 0; i < images.size(); i++) {
            int duration = i == 0 ? 3500 : 3000;
            total += duration;
            frames.add(new TourFrame(images.get(i), captions.get(i), duration, motions[i % motions.length]));
        }
        return new TourManifest(l.getId(), l.getTitle(), l.getLocation(), frames, total, "ambient-soft");
    }
}
