package com.nueetemoins.backend.auth;

import static java.nio.charset.StandardCharsets.UTF_8;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@RestController
@RequiredArgsConstructor
public class NeonWebhookController {
    private final NeonWebhookVerifier verifier;
    private final AuthEmailService emails;
    private final ObjectMapper mapper;

    @PostMapping("/api/webhooks/neon")
    public ResponseEntity<Void> handle(
            @RequestBody byte[] body,
            @RequestHeader(value = "x-neon-signature", required = false) String signature,
            @RequestHeader(value = "x-neon-signature-kid", required = false) String kid,
            @RequestHeader(value = "x-neon-timestamp", required = false) String timestamp) throws Exception {
        String raw = new String(body, UTF_8);
        try {
            verifier.verify(raw, signature, kid, timestamp);
        } catch (Exception e) {
            log.warn("Webhook Neon rejeté : {}", e.getMessage());
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

       JsonNode payload = mapper.readTree(raw);
        String type = payload.path("event_type").asString();
        log.info("Webhook Neon reçu : {} ({})", type, payload.path("event_data").path("link_type").asString());
        if ("send.magic_link".equals(payload.path("event_type").asString())) {
            emails.sendLink(payload.path("user"), payload.path("event_data"));
        }
        return ResponseEntity.noContent().build();
    }
}