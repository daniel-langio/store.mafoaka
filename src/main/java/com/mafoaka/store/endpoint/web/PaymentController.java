package com.mafoaka.store.endpoint.web;

import com.mafoaka.store.endpoint.rest.validator.order.PapiSignatureValidator;
import com.mafoaka.store.exception.NotFoundException;
import com.mafoaka.store.exception.UnauthorizedException;
import com.mafoaka.store.model.order.OrderRecord;
import com.mafoaka.store.model.order.PaymentStatus;
import com.mafoaka.store.service.order.OrderService;
import jakarta.servlet.http.HttpSession;
import java.security.Principal;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** The Papi webhook, a legacy alias of /v1/payment-notifications, and the page the customer lands on after paying. */
@Controller
class PaymentController {
    private final OrderService orders;
    private final PapiSignatureValidator signatureValidator;
    private final Layout layout;
    private final JsonMapper json = JsonMapper.builder().build();

    PaymentController(OrderService orders, PapiSignatureValidator signatureValidator, Layout layout) {
        this.orders = orders; this.signatureValidator = signatureValidator; this.layout = layout;
    }

    @PostMapping("/papi/notify")
    ResponseEntity<Void> notify(@RequestBody byte[] body, @RequestHeader(value = "X-Papi-Signature", required = false) String signature) {
        try {
            signatureValidator.validate(body, signature);
        } catch (UnauthorizedException e) {
            return ResponseEntity.status(401).build();
        }
        JsonNode notification = json.readTree(body);
        try {
            orders.applyNotification(UUID.fromString(notification.path("merchantPaymentReference").asString("")),
                    notification.path("notificationToken").asString(""), status(notification.path("paymentStatus").asString("")));
        } catch (IllegalArgumentException | NotFoundException ignored) { /* not one of our references */ }
        return ResponseEntity.ok().build();
    }

    private PaymentStatus status(String paymentStatus) {
        try { return PaymentStatus.valueOf(paymentStatus); }
        catch (IllegalArgumentException e) { return PaymentStatus.PENDING; }
    }

    @GetMapping("/orders/{id}")
    String result(@PathVariable UUID id, Model m, HttpSession s, Principal p) {
        layout.fill(m, s, p);
        OrderRecord order = orders.refresh(id);
        m.addAttribute("order", order);
        m.addAttribute("downloads", orders.downloads(order));
        return "order";
    }
}
