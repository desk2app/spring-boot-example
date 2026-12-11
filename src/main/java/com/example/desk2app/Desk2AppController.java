package com.example.desk2app;

import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class Desk2AppController {

    private static final Logger log = LoggerFactory.getLogger(Desk2AppController.class);
    private final Desk2App desk2app;

    public Desk2AppController(Desk2App desk2app) {
        this.desk2app = desk2app;
    }

    // Replace with your own user (with Spring Security: the authenticated principal). desk2app only needs a stable id.
    private Map<String, String> currentUser() {
        return Map.of("id", "demo-user", "name", "Demo user");
    }

    @PostMapping("/desk2app/pair")
    public Map<String, Object> pair() {
        var user = currentUser();
        return desk2app.createPairing(user.get("id"), user.get("name")); // {"code", "url", "expiresAt"}
    }

    @PostMapping("/orders")
    public Map<String, Object> createOrder(@RequestBody Map<String, Object> order) {
        // save the order in your database first
        desk2app.sendNotification(Map.of(
                "userId", String.valueOf(order.get("ownerId")),
                "title", "New order #" + order.get("id"),
                "body", "€" + order.get("total") + " from " + order.get("customer"),
                "deepLink", "/orders/" + order.get("id"),
                "dedupeKey", "order-" + order.get("id")));
        return Map.of("ok", true);
    }

    @PostMapping("/quotes/{quote}/send")
    public Map<String, Object> sendQuote(@PathVariable String quote) {
        var approval = desk2app.requestApproval(Map.of(
                "userId", currentUser().get("id"),
                "title", "Send quote " + quote + "?",
                "body", "€1,250 excl. VAT to Acme BV",
                "deepLink", "/quotes/" + quote));
        return Map.of("approvalId", approval.get("id")); // save it with the quote
    }

    @PostMapping("/desk2app/webhook")
    public ResponseEntity<String> webhook(@RequestBody String raw,
                                          @RequestHeader(value = "desk2app-signature", required = false) String signature) {
        Map<String, Object> event;
        try {
            event = desk2app.verifyWebhook(raw, signature);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body("Invalid signature");
        }
        if ("approval.decided".equals(event.get("type"))
                && event.get("data") instanceof Map<?, ?> data && "approve".equals(data.get("decision"))) {
            log.info("approved {}", data.get("approvalId")); // send the quote
        }
        return ResponseEntity.ok("{\"ok\":true}");
    }
}
