package com.mafoaka.store.service.order;

import com.mafoaka.store.exception.BadGatewayException;
import com.mafoaka.store.exception.BadRequestException;
import com.mafoaka.store.exception.NotFoundException;
import com.mafoaka.store.model.cart.Cart;
import com.mafoaka.store.model.cart.CartLine;
import com.mafoaka.store.model.order.Download;
import com.mafoaka.store.model.order.OrderRecord;
import com.mafoaka.store.model.order.OrderStatus;
import com.mafoaka.store.model.order.PaymentLink;
import com.mafoaka.store.model.order.PaymentStatus;
import com.mafoaka.store.repository.DownloadRepository;
import com.mafoaka.store.repository.OrderRepository;
import com.mafoaka.store.service.cart.CartService;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OrderService {
    private static final Duration LINK_LIFETIME = Duration.ofDays(7);
    private static final long MINIMUM_ORDER_MGA = 300;
    private final OrderRepository orders;
    private final DownloadRepository downloads;
    private final CartService cart;
    private final Papi papi;
    private final Mailer mailer;
    private final DownloadTokenGenerator tokens;
    private final String baseUrl;

    OrderService(OrderRepository orders, DownloadRepository downloads, CartService cart, Papi papi, Mailer mailer,
                 DownloadTokenGenerator tokens, @Value("${app.base-url}") String baseUrl) {
        this.orders = orders; this.downloads = downloads; this.cart = cart; this.papi = papi; this.mailer = mailer; this.tokens = tokens; this.baseUrl = baseUrl;
    }

    /** Creates a pending order from the cart with its payment link and one download per purchased file, then empties the cart. */
    public OrderRecord checkout(Cart guest, UUID userId, String name, String email) {
        List<CartLine> lines = cart.lines(guest, userId);
        if (lines.isEmpty()) throw new BadRequestException("Add items and enter a valid name and email.");
        BigDecimal total = lines.stream().map(CartLine::subtotal).reduce(BigDecimal.ZERO, BigDecimal::add);
        long amountMga = total.setScale(0, RoundingMode.HALF_UP).longValue();
        if (!papi.enabled()) throw new BadGatewayException("Payments are not configured.");
        if (amountMga < MINIMUM_ORDER_MGA) throw new BadRequestException("Minimum order is 300 Ar.");
        String deliveryText = lines.stream().filter(l -> l.product().digital() && l.product().deliveryText() != null)
                .map(l -> l.product().name() + ":\n" + l.product().deliveryText()).collect(Collectors.joining("\n\n"));
        OrderRecord pending = orders.save(OrderRecord.builder().userId(userId).customerName(name.trim()).email(email.trim()).total(total).deliveryText(deliveryText).build());
        OrderRecord started;
        try {
            PaymentLink link = papi.createLink(pending.id().toString(), amountMga, pending.customerName(), "MAFOAKA order " + pending.id(), baseUrl);
            started = orders.save(pending.toBuilder().amountMga(amountMga).notificationToken(link.notificationToken()).payUrl(link.paymentLink()).build());
        } catch (BadGatewayException e) {
            orders.save(pending.toBuilder().status(OrderStatus.FAILED).build());
            throw new BadGatewayException("Could not start the payment. Please try again.");
        }
        lines.stream().filter(l -> l.product().fileKey() != null).forEach(l -> downloads.save(Download.builder().token(tokens.next()).orderId(started.id())
                .productName(l.product().name()).fileKey(l.product().fileKey()).fileName(l.product().fileName()).build()));
        cart.clear(guest, userId);
        return started;
    }

    public OrderRecord findById(UUID orderId) {
        return orders.findById(orderId).orElseThrow(() -> new NotFoundException("Order " + orderId + " does not exist."));
    }

    /** The order, asking Papi for the payment status when the webhook has not arrived yet. */
    @Transactional
    public OrderRecord refresh(UUID orderId) {
        OrderRecord order = findById(orderId);
        if (order.status() != OrderStatus.PENDING || order.notificationToken() == null) return order;
        try { return apply(order, papi.status(orderId.toString())); }
        catch (BadGatewayException e) { return order; /* shows PENDING, the user can refresh */ }
    }

    public List<Download> downloads(OrderRecord order) {
        return order.status() == OrderStatus.PAID ? downloads.findByOrderId(order.id()) : List.of();
    }

    /** A page of the download links of an order, empty while it is not paid. */
    public List<Download> downloads(UUID orderId, int page, int pageSize) {
        return findById(orderId).status() == OrderStatus.PAID ? downloads.findPageByOrderId(orderId, page, pageSize) : List.of();
    }

    @Transactional
    public OrderRecord applyNotification(UUID orderId, String notificationToken, PaymentStatus status) {
        OrderRecord order = findById(orderId);
        if (order.notificationToken() == null || !order.notificationToken().equals(notificationToken))
            throw new NotFoundException("Order " + orderId + " does not exist.");
        return apply(order, status);
    }

    /** SUCCESS is final and never overwritten; FAILED may be retried on the same link, so a later SUCCESS wins. */
    private OrderRecord apply(OrderRecord order, PaymentStatus status) {
        if (order.status() == OrderStatus.PAID) return order;
        if (status == PaymentStatus.FAILED) return orders.save(order.toBuilder().status(OrderStatus.FAILED).build());
        if (status != PaymentStatus.SUCCESS) return order;
        StringBuilder links = new StringBuilder();
        for (Download download : downloads.findByOrderId(order.id())) {
            downloads.save(download.toBuilder().expiresAt(Instant.now().plus(LINK_LIFETIME)).build());
            links.append(download.productName()).append(": ").append(baseUrl).append("/download/").append(download.token()).append("\n");
        }
        OrderRecord paid = orders.save(order.toBuilder().status(OrderStatus.PAID).build());
        mailer.send(paid.email(), "Your MAFOAKA order", "Hi " + paid.customerName() + ",\n\nThank you! Payment received for order " + paid.id() + ".\n\n"
                + (links.isEmpty() ? "" : "Your downloads (each link works once and expires in 7 days):\n" + links + "\n")
                + (paid.deliveryText() == null ? "" : paid.deliveryText() + "\n\n") + "MAFOAKA");
        return paid;
    }
}
