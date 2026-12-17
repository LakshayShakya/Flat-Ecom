package com.flatecom.service;

import com.flatecom.dto.Dtos.*;
import com.flatecom.model.Listing;
import com.flatecom.model.Payment;
import com.flatecom.model.User;
import com.flatecom.repository.ListingRepository;
import com.flatecom.repository.PaymentRepository;
import com.flatecom.repository.UserRepository;
import com.flatecom.util.GlobalExceptionHandler.ApiException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.util.*;

@Service
public class PaymentService {

    private static final Logger log = LoggerFactory.getLogger(PaymentService.class);

    private final PaymentRepository paymentRepository;
    private final UserRepository userRepository;
    private final ListingRepository listingRepository;

    @Value("${app.payments.razorpay.key-id}") private String keyId;
    @Value("${app.payments.razorpay.key-secret}") private String keySecret;
    @Value("${app.pricing.contact-unlock}") private long contactUnlockPrice;
    @Value("${app.pricing.listing-pictures}") private long picturesPrice;
    @Value("${app.pricing.listing-video}") private long videoPrice;
    @Value("${app.otp.expose-dev-code:true}") private boolean devMode;

    public PaymentService(PaymentRepository paymentRepository, UserRepository userRepository,
                          ListingRepository listingRepository) {
        this.paymentRepository = paymentRepository;
        this.userRepository = userRepository;
        this.listingRepository = listingRepository;
    }

    public long priceOf(String type) {
        return switch (type) {
            case "CONTACT_UNLOCK" -> contactUnlockPrice;
            case "LISTING_PICTURES" -> picturesPrice;
            case "LISTING_VIDEO" -> videoPrice;
            default -> throw new ApiException("Unknown payment type: " + type, HttpStatus.BAD_REQUEST);
        };
    }

    @Transactional
    public OrderResponse createOrder(CreateOrderRequest req, Long userId) {
        String type = req.type().toUpperCase();
        long amount = priceOf(type);

        if ("CONTACT_UNLOCK".equals(type)) {
            User u = userRepository.findById(userId).orElseThrow(() ->
                    new ApiException("User not found", HttpStatus.NOT_FOUND));
            if (Boolean.TRUE.equals(u.getContactUnlocked())) {
                throw new ApiException("Contacts already unlocked on your account.", HttpStatus.CONFLICT);
            }
        }
        if (req.listingId() != null && !"CONTACT_UNLOCK".equals(type)) {
            Listing l = listingRepository.findById(req.listingId()).orElseThrow(() ->
                    new ApiException("Listing not found", HttpStatus.NOT_FOUND));
            if (!l.getBrokerId().equals(userId)) {
                throw new ApiException("This is not your listing.", HttpStatus.FORBIDDEN);
            }
            if (paymentRepository.existsByUserIdAndTypeAndStatusAndListingId(userId, type, "COMPLETED", req.listingId())) {
                throw new ApiException("Already purchased for this listing.", HttpStatus.CONFLICT);
            }
        }

        String orderId = "order_" + UUID.randomUUID().toString().replace("-", "").substring(0, 18);
        Payment p = Payment.builder()
                .userId(userId).type(type).amount(amount).status("PENDING")
                .razorpayOrderId(orderId).listingId(req.listingId())
                .build();
        paymentRepository.save(p);

        // In production: call Razorpay Orders API here and return its order id + key.
        return new OrderResponse(orderId, amount * 100, "INR", keyId, "PENDING",
                devMode ? "mockpay_" + UUID.randomUUID().toString().substring(0, 12) : null);
    }

    @Transactional
    public PaymentResponse verify(VerifyPaymentRequest req, Long userId) {
        Payment p = paymentRepository.findByRazorpayOrderId(req.orderId()).orElseThrow(() ->
                new ApiException("Order not found", HttpStatus.NOT_FOUND));
        if (!p.getUserId().equals(userId)) {
            throw new ApiException("This order belongs to another user.", HttpStatus.FORBIDDEN);
        }
        if ("COMPLETED".equals(p.getStatus())) {
            return new PaymentResponse(p.getId(), p.getType(), p.getAmount(), p.getStatus(), p.getCreatedAt());
        }

        boolean signatureOk = devMode || verifySignature(req.orderId(), req.razorpayPaymentId(), req.signature());
        if (!signatureOk) {
            p.setStatus("FAILED");
            paymentRepository.save(p);
            throw new ApiException("Payment signature verification failed.", HttpStatus.BAD_REQUEST);
        }

        p.setStatus("COMPLETED");
        p.setRazorpayPaymentId(req.razorpayPaymentId());
        paymentRepository.save(p);
        applyEntitlement(p);
        return new PaymentResponse(p.getId(), p.getType(), p.getAmount(), p.getStatus(), p.getCreatedAt());
    }

    private boolean verifySignature(String orderId, String paymentId, String signature) {
        if (signature == null) return false;
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(keySecret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] hash = mac.doFinal((orderId + "|" + paymentId).getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : hash) sb.append(String.format("%02x", b));
            return sb.toString().equals(signature);
        } catch (Exception e) {
            return false;
        }
    }

    /** Called on success (and by the webhook) - idempotent. */
    @Transactional
    public void applyEntitlement(Payment p) {
        switch (p.getType()) {
            case "CONTACT_UNLOCK" -> {
                User u = userRepository.findById(p.getUserId()).orElse(null);
                if (u != null && !Boolean.TRUE.equals(u.getContactUnlocked())) {
                    u.setContactUnlocked(true);
                    u.setContactUnlockedAt(java.time.LocalDateTime.now());
                    userRepository.save(u);
                }
            }
            case "LISTING_VIDEO" -> {
                if (p.getListingId() != null) {
                    listingRepository.findById(p.getListingId()).ifPresent(l -> {
                        l.setVideoUrl("/tour/" + l.getId());
                        l.setHasVideoTour(true);
                        listingRepository.save(l);
                    });
                }
            }
            case "LISTING_PICTURES" -> log.info("Picture quota unlocked for user {}", p.getUserId());
            default -> { }
        }
    }

    public boolean hasUnlockedContact(Long userId) {
        return userRepository.findById(userId)
                .map(u -> Boolean.TRUE.equals(u.getContactUnlocked())).orElse(false);
    }

    public List<PaymentResponse> history(Long userId) {
        return paymentRepository.findByUserIdOrderByCreatedAtDesc(userId).stream()
                .map(p -> new PaymentResponse(p.getId(), p.getType(), p.getAmount(), p.getStatus(), p.getCreatedAt()))
                .toList();
    }

    /** Razorpay webhook - the authoritative source of truth in production. */
    @Transactional
    public void handleWebhook(String payload) {
        log.info("Razorpay webhook received ({} bytes)", payload == null ? 0 : payload.length());
        // Parse payload, locate payment by order_id, mark COMPLETED, applyEntitlement(p).
    }
}
