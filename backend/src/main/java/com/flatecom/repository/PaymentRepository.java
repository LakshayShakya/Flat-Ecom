package com.flatecom.repository;

import com.flatecom.model.Payment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PaymentRepository extends JpaRepository<Payment, Long> {
    List<Payment> findByUserIdOrderByCreatedAtDesc(Long userId);
    Optional<Payment> findByRazorpayOrderId(String razorpayOrderId);
    boolean existsByUserIdAndTypeAndStatus(Long userId, String type, String status);
    boolean existsByUserIdAndTypeAndStatusAndListingId(Long userId, String type, String status, Long listingId);
}
