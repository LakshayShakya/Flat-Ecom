package com.flatecom.controller;

import com.flatecom.dto.Dtos.ChatMessageResponse;
import com.flatecom.dto.Dtos.ChatSendRequest;
import com.flatecom.service.ChatService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/chat")
public class ChatController {

    private final ChatService chatService;

    public ChatController(ChatService chatService) {
        this.chatService = chatService;
    }

    @PostMapping
    public ResponseEntity<ChatMessageResponse> send(@Valid @RequestBody ChatSendRequest req,
                                                    Authentication auth) {
        return ResponseEntity.ok(chatService.send(req, (Long) auth.getPrincipal()));
    }

    @GetMapping("/{listingId}")
    public ResponseEntity<List<ChatMessageResponse>> thread(@PathVariable Long listingId,
                                                            @RequestParam(required = false) Long with,
                                                            Authentication auth) {
        return ResponseEntity.ok(chatService.thread(listingId, (Long) auth.getPrincipal(), with));
    }

    @GetMapping("/unread")
    public ResponseEntity<Map<String, Long>> unread(Authentication auth) {
        return ResponseEntity.ok(Map.of("count", chatService.unreadCount((Long) auth.getPrincipal())));
    }

    @PostMapping("/read")
    public ResponseEntity<Void> markRead(Authentication auth) {
        chatService.markRead((Long) auth.getPrincipal());
        return ResponseEntity.noContent().build();
    }
}
