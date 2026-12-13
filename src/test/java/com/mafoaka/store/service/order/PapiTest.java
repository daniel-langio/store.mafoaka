package com.mafoaka.store.service.order;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.mafoaka.store.exception.BadGatewayException;
import com.mafoaka.store.model.order.PaymentLink;
import com.mafoaka.store.model.order.PaymentStatus;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class PapiTest {
    private static final String SECRET = "pwhsec_5f1c2b7e9a0d4c3b8e6f1a2d9c7b4e0f3a6d8c1b5e9f2a7d4c0b3e6f9a1d8c2b";
    private static final byte[] BODY = "{\"paymentReference\":\"PAPI-TEST-0001\",\"paymentStatus\":\"SUCCESS\",\"amount\":150000}".getBytes(StandardCharsets.UTF_8);
    private static final String SIGNATURE = "t=1757750400,v1=66c446f11f07c733a8ded2580681d7e0430cc490637479178506fd2a66595d53";

    private final RestClient.Builder builder = RestClient.builder().baseUrl("https://papi.test");
    private final MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
    private final Papi papi = new Papi(builder.build(), "key", SECRET);

    @Test void documentedVectorVerifies() {
        assertTrue(papi.verify(BODY, SIGNATURE, 0));
        assertFalse(papi.verify("x".getBytes(StandardCharsets.UTF_8), SIGNATURE, 0));
        assertFalse(papi.verify(BODY, SIGNATURE, 300)); // timestamp long past
        assertFalse(papi.verify(BODY, SIGNATURE));
        assertFalse(papi.verify(BODY, null, 0));
        assertFalse(papi.verify(BODY, "t=abc,v1=zz", 0));
        assertFalse(new Papi(builder.build(), "key", "").verify(BODY, SIGNATURE, 0));
    }

    @Test void isEnabledWithAnApiKey() {
        assertTrue(papi.enabled());
        assertFalse(new Papi(builder.build(), "", SECRET).enabled());
    }

    @Test void createsAPaymentLink() {
        server.expect(requestTo("https://papi.test/payment-links")).andExpect(header("Token", "key"))
                .andRespond(withSuccess("{\"data\":{\"notificationToken\":\"tok\",\"paymentLink\":\"https://pay/x\"}}", MediaType.APPLICATION_JSON));
        assertEquals(new PaymentLink("tok", "https://pay/x"), papi.createLink("ref", 500, "Hery", "order", "https://store"));
    }

    @Test void readsThePaymentStatus() {
        server.expect(requestTo("https://papi.test/payment-links/ref")).andRespond(withSuccess("{\"data\":{\"paymentStatus\":\"SUCCESS\"}}", MediaType.APPLICATION_JSON));
        assertEquals(PaymentStatus.SUCCESS, papi.status("ref"));
        server.reset();
        server.expect(requestTo("https://papi.test/payment-links/ref")).andRespond(withSuccess("{\"data\":{\"paymentStatus\":\"WEIRD\"}}", MediaType.APPLICATION_JSON));
        assertEquals(PaymentStatus.PENDING, papi.status("ref"));
    }

    @Test void reportsPapiFailuresAsBadGateway() {
        server.expect(requestTo("https://papi.test/payment-links/ref")).andRespond(withServerError());
        assertThrows(BadGatewayException.class, () -> papi.status("ref"));
        server.reset();
        server.expect(requestTo("https://papi.test/payment-links/ref")).andRespond(withSuccess("{}", MediaType.APPLICATION_JSON));
        assertThrows(BadGatewayException.class, () -> papi.status("ref"));
    }

    @Test void springBuildsItWithTheApiKeyAndTheWebhookSecret() {
        assertTrue(new Papi("key", SECRET).enabled());
    }
}
