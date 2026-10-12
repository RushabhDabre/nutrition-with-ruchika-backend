package com.dietitian.controller.webhookcontroller;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/webhooks/whatsapp")
public class WhatsAppWebhookController {

    private static final Logger log = LoggerFactory.getLogger(WhatsAppWebhookController.class);

    @Value("${whatsapp.api.verify-token:nutrition_ruchika_wa_verify_2026}")
    private String configuredVerifyToken;

    /**
     * Webhook verification endpoint called by Meta / WhatsApp.
     * When configuring the webhook in the Meta Developers portal:
     * Meta sends GET with parameters:
     *   hub.mode = "subscribe"
     *   hub.verify_token = <your verify token>
     *   hub.challenge = <random challenge string>
     *
     * The server must validate the verify_token and return the hub.challenge string with 200 OK.
     */
    @GetMapping(produces = MediaType.TEXT_PLAIN_VALUE)
    public ResponseEntity<String> verifyWebhook(
            @RequestParam(value = "hub.mode", required = false) String mode,
            @RequestParam(value = "hub.verify_token", required = false) String token,
            @RequestParam(value = "hub.challenge", required = false) String challenge) {

        log.info("Received WhatsApp webhook verification handshake: mode={}, token={}, challenge={}", mode, token, challenge);

        if ("subscribe".equals(mode) && configuredVerifyToken != null && configuredVerifyToken.equals(token)) {
            log.info("WhatsApp webhook handshake succeeded! Responding with challenge.");
            return ResponseEntity.ok(challenge != null ? challenge : "");
        }

        log.warn("WhatsApp webhook handshake failed. Expected verify-token: '{}', Received token: '{}'",
                configuredVerifyToken, token);
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body("Verification token mismatch");
    }

    /**
     * Incoming webhook payload handler for delivery status updates and messages.
     * Meta requires a prompt 200 OK response.
     */
    @PostMapping
    public ResponseEntity<Void> handleWebhookEvent(@RequestBody String payload) {
        log.info("Received WhatsApp webhook event payload: {}", payload);
        return ResponseEntity.ok().build();
    }
}
