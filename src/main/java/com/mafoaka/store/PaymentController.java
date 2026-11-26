package com.mafoaka.store;

import java.time.Instant;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Papi webhook and the page the customer lands on after paying. */
@Controller
class PaymentController {
    private final OrderRepo orders;
    private final Papi papi;
    private final Mailer mailer;
    private final Layout layout;
    private final DownloadRepo downloads;
    private final String baseUrl;
    private static final java.time.Duration LINK_LIFETIME = java.time.Duration.ofDays(7);
    private final JsonMapper json = JsonMapper.builder().build();

    PaymentController(OrderRepo orders, Papi papi, Mailer mailer, DownloadRepo downloads, Layout layout, @org.springframework.beans.factory.annotation.Value("${app.base-url}") String baseUrl) {
        this.orders = orders; this.papi = papi; this.mailer = mailer; this.downloads = downloads; this.layout = layout; this.baseUrl = baseUrl;
    }

    @PostMapping("/papi/notify")
    @Transactional
    ResponseEntity<Void> notify(@RequestBody byte[] body, @RequestHeader(value = "X-Papi-Signature", required = false) String sig) {
        if (!papi.verify(body, sig)) return ResponseEntity.status(401).build();
        JsonNode n = json.readTree(body);
        try {
            orders.findById(UUID.fromString(n.path("merchantPaymentReference").asString(""))).ifPresent(o -> {
                if (o.notificationToken != null && o.notificationToken.equals(n.path("notificationToken").asString(""))) apply(o, n.path("paymentStatus").asString(""));
            });
        } catch (IllegalArgumentException ignored) { /* not one of our references */ }
        return ResponseEntity.ok().build();
    }

    @GetMapping("/orders/{id}")
    @Transactional
    String result(@PathVariable UUID id, Model m, jakarta.servlet.http.HttpSession s, java.security.Principal p) {
        layout.fill(m, s, p);
        OrderRecord o = orders.findById(id).orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.NOT_FOUND));
        if (o.status.equals("PENDING") && o.notificationToken != null) {
            try { apply(o, papi.status(id.toString()).path("paymentStatus").asString("")); } catch (RuntimeException ignored) { /* show PENDING, user can refresh */ }
        }
        m.addAttribute("order", o);
        m.addAttribute("downloads", o.status.equals("PAID") ? downloads.findByOrderId(id) : java.util.List.of());
        return "order";
    }

    /** SUCCESS is final and never overwritten; FAILED may be retried on the same link, so a later SUCCESS wins. */
    private void apply(OrderRecord o, String paymentStatus) {
        if (o.status.equals("PAID")) return;
        if (paymentStatus.equals("SUCCESS")) {
            o.status = "PAID";
            var links = new StringBuilder();
            for (Download d : downloads.findByOrderId(o.getId())) {
                d.expiresAt = Instant.now().plus(LINK_LIFETIME);
                links.append(d.productName).append(": ").append(baseUrl).append("/download/").append(d.token).append("\n");
            }
            mailer.send(o.email, "Your MAFOAKA order", "Hi " + o.customerName + ",\n\nThank you! Payment received for order " + o.getId() + ".\n\n"
                    + (links.isEmpty() ? "" : "Your downloads (each link works once and expires in 7 days):\n" + links + "\n")
                    + (o.delivery == null ? "" : o.delivery + "\n\n") + "MAFOAKA");
        }
        else if (paymentStatus.equals("FAILED")) o.status = "FAILED";
    }
}
