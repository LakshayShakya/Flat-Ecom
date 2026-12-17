package com.flatecom.controller;

import com.flatecom.dto.Dtos.*;
import com.flatecom.service.PaymentService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/payments")
public class PaymentController {

    private final PaymentService paymentService;

    public PaymentController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    @PostMapping("/create-order")
    public ResponseEntity<OrderResponse> createOrder(@Valid @RequestBody CreateOrderRequest req,
                                                     Authentication auth) {
        return ResponseEntity.ok(paymentService.createOrder(req, (Long) auth.getPrincipal()));
    }

    @PostMapping("/verify")
    public ResponseEntity<PaymentResponse> verify(@Valid @RequestBody VerifyPaymentRequest req,
                                                  Authentication auth) {
        return ResponseEntity.ok(paymentService.verify(req, (Long) auth.getPrincipal()));
    }

    @GetMapping("/history")
    public ResponseEntity<List<PaymentResponse>> history(Authentication auth) {
        return ResponseEntity.ok(paymentService.history((Long) auth.getPrincipal()));
    }

    @PostMapping("/webhook")
    public ResponseEntity<String> webhook(@RequestBody String payload) {
        paymentService.handleWebhook(payload);
        return ResponseEntity.ok("ok");
    }
}
