package com.flatecom.service;

import com.flatecom.dto.Dtos.ChatMessageResponse;
import com.flatecom.dto.Dtos.ChatSendRequest;
import com.flatecom.model.ChatMessage;
import com.flatecom.model.Listing;
import com.flatecom.repository.ChatMessageRepository;
import com.flatecom.repository.ListingRepository;
import com.flatecom.util.GlobalExceptionHandler.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class ChatService {

    private final ChatMessageRepository chatRepository;
    private final ListingRepository listingRepository;
    private final PaymentService paymentService;

    public ChatService(ChatMessageRepository chatRepository, ListingRepository listingRepository,
                       PaymentService paymentService) {
        this.chatRepository = chatRepository;
        this.listingRepository = listingRepository;
        this.paymentService = paymentService;
    }

    /** Hard gate: brokers cannot be messaged before the Rs 49 contact unlock. */
    @Transactional
    public ChatMessageResponse send(ChatSendRequest req, Long senderId) {
        Listing listing = listingRepository.findById(req.listingId()).orElseThrow(() ->
                new ApiException("Listing not found", HttpStatus.NOT_FOUND));

        boolean isBroker = listing.getBrokerId().equals(senderId);
        if (!isBroker && !paymentService.hasUnlockedContact(senderId)) {
            throw new ApiException("Unlock broker contacts (Rs 49) to start chatting.", HttpStatus.PAYMENT_REQUIRED);
        }
        if (req.message().length() > 1000) {
            throw new ApiException("Message too long (max 1000 characters).", HttpStatus.BAD_REQUEST);
        }

        Long receiver = isBroker ? null : listing.getBrokerId();
        ChatMessage msg = ChatMessage.builder()
                .listingId(req.listingId())
                .senderId(senderId)
                .receiverId(receiver == null ? senderId : receiver)
                .message(req.message().trim())
                .build();
        return toDto(chatRepository.save(msg));
    }

    public List<ChatMessageResponse> thread(Long listingId, Long userId, Long otherId) {
        Long brokerId = listingRepository.findById(listingId)
                .orElseThrow(() -> new ApiException("Listing not found", HttpStatus.NOT_FOUND)).getBrokerId();
        Long a = userId;
        Long b = otherId != null ? otherId : brokerId;
        var msgs = chatRepository
                .findByListingIdAndSenderIdAndReceiverIdOrListingIdAndSenderIdAndReceiverIdOrderByCreatedAtAsc(
                        listingId, a, b, listingId, b, a);
        return msgs.stream().map(this::toDto).toList();
    }

    public long unreadCount(Long userId) {
        return chatRepository.countByReceiverIdAndReadFalse(userId);
    }

    @Transactional
    public void markRead(Long userId) {
        var unread = chatRepository.findByReceiverIdAndReadFalse(userId);
        unread.forEach(m -> m.setRead(true));
        chatRepository.saveAll(unread);
    }

    private ChatMessageResponse toDto(ChatMessage m) {
        return new ChatMessageResponse(m.getId(), m.getListingId(), m.getSenderId(), m.getReceiverId(),
                m.getMessage(), m.getRead(), m.getCreatedAt());
    }
}
