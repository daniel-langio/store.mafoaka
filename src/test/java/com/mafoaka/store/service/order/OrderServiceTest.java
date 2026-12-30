package com.mafoaka.store.service.order;

import static java.util.UUID.randomUUID;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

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
import com.mafoaka.store.model.product.Product;
import com.mafoaka.store.repository.DownloadRepository;
import com.mafoaka.store.repository.OrderRepository;
import com.mafoaka.store.service.cart.CartService;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class OrderServiceTest {
    private final OrderRepository orders = mock(OrderRepository.class);
    private final DownloadRepository downloads = mock(DownloadRepository.class);
    private final CartService cart = mock(CartService.class);
    private final Papi papi = mock(Papi.class);
    private final Mailer mailer = mock(Mailer.class);
    private final DownloadTokenGenerator tokens = mock(DownloadTokenGenerator.class);
    private final OrderService service = new OrderService(orders, downloads, cart, papi, mailer, tokens, "https://store");
    private final Cart guest = new Cart();

    private CartLine line(String price, int quantity, boolean digital, String deliveryText, String fileKey) {
        return new CartLine(Product.builder().id(randomUUID()).name("Zine").price(new BigDecimal(price)).digital(digital).deliveryText(deliveryText).fileKey(fileKey).fileName("z.zip").build(), quantity);
    }

    private OrderRecord pendingOrder(UUID id, String token) {
        return OrderRecord.builder().id(id).customerName("Hery").email("h@x.io").total(BigDecimal.TEN).notificationToken(token).payUrl("https://pay").build();
    }

    @Test void checkoutCreatesTheOrderThePaymentLinkAndTheDownloads() {
        UUID userId = randomUUID(), orderId = randomUUID();
        when(cart.lines(guest, userId)).thenReturn(List.of(line("1000", 2, true, "Thanks", "fk"), line("500", 1, false, null, null)));
        when(papi.enabled()).thenReturn(true);
        when(orders.save(any(OrderRecord.class))).thenAnswer(i -> {
            OrderRecord order = i.getArgument(0);
            return order.id() == null ? order.toBuilder().id(orderId).build() : order;
        });
        when(papi.createLink(orderId.toString(), 2500, "Hery", "MAFOAKA order " + orderId, "https://store")).thenReturn(new PaymentLink("tok", "https://pay"));
        when(tokens.next()).thenReturn("dl-token");
        OrderRecord order = service.checkout(guest, userId, " Hery ", " h@x.io ");
        assertEquals("https://pay", order.payUrl());
        assertEquals("tok", order.notificationToken());
        assertEquals(2500L, order.amountMga());
        assertEquals(userId, order.userId());
        assertEquals("Zine:\nThanks", order.deliveryText());
        assertEquals("Hery", order.customerName());
        ArgumentCaptor<Download> saved = ArgumentCaptor.forClass(Download.class);
        verify(downloads).save(saved.capture());
        assertEquals("dl-token", saved.getValue().token());
        assertEquals(orderId, saved.getValue().orderId());
        assertEquals("fk", saved.getValue().fileKey());
        verify(cart).clear(guest, userId);
    }

    @Test void checkoutRefusesAnEmptyCart() {
        when(cart.lines(guest, null)).thenReturn(List.of());
        assertThrows(BadRequestException.class, () -> service.checkout(guest, null, "Hery", "h@x.io"));
    }

    @Test void checkoutRefusesWhenPaymentsAreNotConfigured() {
        when(cart.lines(guest, null)).thenReturn(List.of(line("1000", 1, false, null, null)));
        when(papi.enabled()).thenReturn(false);
        assertEquals("Payments are not configured.", assertThrows(BadGatewayException.class, () -> service.checkout(guest, null, "Hery", "h@x.io")).getMessage());
        verify(orders, never()).save(any());
    }

    @Test void checkoutRefusesATotalUnderTheMinimum() {
        when(cart.lines(guest, null)).thenReturn(List.of(line("299", 1, false, null, null)));
        when(papi.enabled()).thenReturn(true);
        assertEquals("Minimum order is 300 Ar.", assertThrows(BadRequestException.class, () -> service.checkout(guest, null, "Hery", "h@x.io")).getMessage());
    }

    @Test void checkoutMarksTheOrderFailedWhenPapiFails() {
        UUID orderId = randomUUID();
        when(cart.lines(guest, null)).thenReturn(List.of(line("1000", 1, false, null, null)));
        when(papi.enabled()).thenReturn(true);
        when(orders.save(any(OrderRecord.class))).thenAnswer(i -> {
            OrderRecord order = i.getArgument(0);
            return order.id() == null ? order.toBuilder().id(orderId).build() : order;
        });
        when(papi.createLink(any(), anyLong(), any(), any(), any())).thenThrow(new BadGatewayException("down"));
        assertEquals("Could not start the payment. Please try again.", assertThrows(BadGatewayException.class, () -> service.checkout(guest, null, "Hery", "h@x.io")).getMessage());
        ArgumentCaptor<OrderRecord> saved = ArgumentCaptor.forClass(OrderRecord.class);
        verify(orders, times(2)).save(saved.capture());
        assertEquals(OrderStatus.FAILED, saved.getAllValues().get(1).status());
        verify(cart, never()).clear(any(), any());
    }

    @Test void findsAnOrderOrFailsWithNotFound() {
        OrderRecord order = pendingOrder(randomUUID(), "tok");
        when(orders.findById(order.id())).thenReturn(Optional.of(order));
        assertSame(order, service.findById(order.id()));
        UUID missing = randomUUID();
        when(orders.findById(missing)).thenReturn(Optional.empty());
        assertThrows(NotFoundException.class, () -> service.findById(missing));
    }

    @Test void refreshAppliesTheStatusReadFromPapi() {
        OrderRecord order = pendingOrder(randomUUID(), "tok");
        when(orders.findById(order.id())).thenReturn(Optional.of(order));
        when(papi.status(order.id().toString())).thenReturn(PaymentStatus.FAILED);
        when(orders.save(any(OrderRecord.class))).thenAnswer(i -> i.getArgument(0));
        assertEquals(OrderStatus.FAILED, service.refresh(order.id()).status());
    }

    @Test void refreshKeepsThePendingOrderWhenPapiIsDown() {
        OrderRecord order = pendingOrder(randomUUID(), "tok");
        when(orders.findById(order.id())).thenReturn(Optional.of(order));
        when(papi.status(order.id().toString())).thenThrow(new BadGatewayException("down"));
        assertSame(order, service.refresh(order.id()));
    }

    @Test void refreshSkipsPapiWhenTheOrderIsSettledOrHasNoPaymentLink() {
        OrderRecord paid = pendingOrder(randomUUID(), "tok").toBuilder().status(OrderStatus.PAID).build();
        OrderRecord unlinked = pendingOrder(randomUUID(), null);
        when(orders.findById(paid.id())).thenReturn(Optional.of(paid));
        when(orders.findById(unlinked.id())).thenReturn(Optional.of(unlinked));
        assertSame(paid, service.refresh(paid.id()));
        assertSame(unlinked, service.refresh(unlinked.id()));
        verifyNoInteractions(papi);
    }

    @Test void listsTheDownloadsOfAPaidOrderOnly() {
        OrderRecord paid = pendingOrder(randomUUID(), "tok").toBuilder().status(OrderStatus.PAID).build();
        List<Download> links = List.of(Download.builder().token("t").build());
        when(downloads.findByOrderId(paid.id())).thenReturn(links);
        assertEquals(links, service.downloads(paid));
        assertTrue(service.downloads(pendingOrder(randomUUID(), "tok")).isEmpty());
    }

    @Test void aSuccessNotificationPaysTheOrderArmsTheLinksAndEmailsTheBuyer() {
        OrderRecord order = pendingOrder(randomUUID(), "tok").toBuilder().deliveryText("Enjoy").build();
        Download download = Download.builder().token("dl").productName("Zine").build();
        when(orders.findById(order.id())).thenReturn(Optional.of(order));
        when(downloads.findByOrderId(order.id())).thenReturn(List.of(download));
        when(orders.save(any(OrderRecord.class))).thenAnswer(i -> i.getArgument(0));
        assertEquals(OrderStatus.PAID, service.applyNotification(order.id(), "tok", PaymentStatus.SUCCESS).status());
        ArgumentCaptor<Download> armed = ArgumentCaptor.forClass(Download.class);
        verify(downloads).save(armed.capture());
        assertNotNull(armed.getValue().expiresAt());
        ArgumentCaptor<String> text = ArgumentCaptor.forClass(String.class);
        verify(mailer).send(eq("h@x.io"), eq("Your MAFOAKA order"), text.capture());
        assertTrue(text.getValue().contains("Zine: https://store/download/dl\n"));
        assertTrue(text.getValue().contains("Enjoy"));
    }

    @Test void aSuccessWithoutDownloadsOrDeliveryEmailsOnlyTheReceipt() {
        OrderRecord order = pendingOrder(randomUUID(), "tok");
        when(orders.findById(order.id())).thenReturn(Optional.of(order));
        when(downloads.findByOrderId(order.id())).thenReturn(List.of());
        when(orders.save(any(OrderRecord.class))).thenAnswer(i -> i.getArgument(0));
        service.applyNotification(order.id(), "tok", PaymentStatus.SUCCESS);
        ArgumentCaptor<String> text = ArgumentCaptor.forClass(String.class);
        verify(mailer).send(any(), any(), text.capture());
        assertFalse(text.getValue().contains("downloads"));
    }

    @Test void aFailedNotificationMarksTheOrderFailedAndALaterSuccessStillWins() {
        OrderRecord failed = pendingOrder(randomUUID(), "tok").toBuilder().status(OrderStatus.FAILED).build();
        when(orders.findById(failed.id())).thenReturn(Optional.of(failed));
        when(downloads.findByOrderId(failed.id())).thenReturn(List.of());
        when(orders.save(any(OrderRecord.class))).thenAnswer(i -> i.getArgument(0));
        assertEquals(OrderStatus.FAILED, service.applyNotification(failed.id(), "tok", PaymentStatus.FAILED).status());
        assertEquals(OrderStatus.PAID, service.applyNotification(failed.id(), "tok", PaymentStatus.SUCCESS).status());
    }

    @Test void aPaidOrderIsNeverOverwritten() {
        OrderRecord paid = pendingOrder(randomUUID(), "tok").toBuilder().status(OrderStatus.PAID).build();
        when(orders.findById(paid.id())).thenReturn(Optional.of(paid));
        assertSame(paid, service.applyNotification(paid.id(), "tok", PaymentStatus.FAILED));
        verify(orders, never()).save(any());
        verifyNoInteractions(mailer);
    }

    @Test void aPendingNotificationChangesNothing() {
        OrderRecord order = pendingOrder(randomUUID(), "tok");
        when(orders.findById(order.id())).thenReturn(Optional.of(order));
        assertSame(order, service.applyNotification(order.id(), "tok", PaymentStatus.PENDING));
        verify(orders, never()).save(any());
    }

    @Test void aNotificationWithAWrongTokenOrNoStoredTokenIsRefused() {
        OrderRecord order = pendingOrder(randomUUID(), "tok");
        OrderRecord unlinked = pendingOrder(randomUUID(), null);
        when(orders.findById(order.id())).thenReturn(Optional.of(order));
        when(orders.findById(unlinked.id())).thenReturn(Optional.of(unlinked));
        assertThrows(NotFoundException.class, () -> service.applyNotification(order.id(), "other", PaymentStatus.SUCCESS));
        assertThrows(NotFoundException.class, () -> service.applyNotification(unlinked.id(), null, PaymentStatus.SUCCESS));
    }

    @Test void listsAPageOfTheDownloadsOfAPaidOrderOnly() {
        OrderRecord paid = pendingOrder(randomUUID(), "tok").toBuilder().status(OrderStatus.PAID).build();
        OrderRecord pending = pendingOrder(randomUUID(), "tok");
        List<Download> page = List.of(Download.builder().token("t").build());
        when(orders.findById(paid.id())).thenReturn(Optional.of(paid));
        when(orders.findById(pending.id())).thenReturn(Optional.of(pending));
        when(downloads.findPageByOrderId(paid.id(), 2, 10)).thenReturn(page);
        assertEquals(page, service.downloads(paid.id(), 2, 10));
        assertTrue(service.downloads(pending.id(), 1, 20).isEmpty());
        UUID missing = randomUUID();
        when(orders.findById(missing)).thenReturn(Optional.empty());
        assertThrows(NotFoundException.class, () -> service.downloads(missing, 1, 20));
    }
}
