package com.flatecom.repository;

import com.flatecom.model.ChatMessage;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ChatMessageRepository extends JpaRepository<ChatMessage, Long> {
    List<ChatMessage> findByListingIdAndSenderIdAndReceiverIdOrListingIdAndSenderIdAndReceiverIdOrderByCreatedAtAsc(
            Long l1, Long s1, Long r1, Long l2, Long s2, Long r2);

    List<ChatMessage> findByReceiverIdAndReadFalse(Long receiverId);

    long countByReceiverIdAndReadFalse(Long receiverId);
}
