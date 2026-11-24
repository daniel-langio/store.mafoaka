package com.mafoaka.store;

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
    private final JsonMapper json = JsonMapper.builder().build();

    PaymentController(OrderRepo orders, Papi papi, Mailer mailer) { this.orders = orders; this.papi = papi; this.mailer = mailer; }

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
    String result(@PathVariable UUID id, Model m) {
        OrderRecord o = orders.findById(id).orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.NOT_FOUND));
        if (o.status.equals("PENDING") && o.notificationToken != null) {
            try { apply(o, papi.status(id.toString()).path("paymentStatus").asString("")); } catch (RuntimeException ignored) { /* show PENDING, user can refresh */ }
        }
        m.addAttribute("order", o);
        return "order";
    }

    /** SUCCESS is final and never overwritten; FAILED may be retried on the same link, so a later SUCCESS wins. */
    private void apply(OrderRecord o, String paymentStatus) {
        if (o.status.equals("PAID")) return;
        if (paymentStatus.equals("SUCCESS")) {
            o.status = "PAID";
            mailer.send(o.email, "Your MAFOAKA order", "Hi " + o.customerName + ",\n\nThank you! Payment received for order " + o.getId() + ".\n\n" + (o.delivery == null ? "" : o.delivery) + "\n\nMAFOAKA");
        }
        else if (paymentStatus.equals("FAILED")) o.status = "FAILED";
    }
}
