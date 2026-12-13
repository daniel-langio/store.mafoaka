package com.mafoaka.store.service.order;

import com.mafoaka.store.exception.BadGatewayException;
import com.mafoaka.store.model.order.PaymentLink;
import com.mafoaka.store.model.order.PaymentStatus;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Map;
import java.util.function.Supplier;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import tools.jackson.databind.JsonNode;

/** papi.mg hosted checkout: creates a payment link, reads its status back and verifies webhook signatures. */
@Service
public class Papi {
    private static final long TOLERANCE_SECONDS = 300;
    private final RestClient http;
    private final String apiKey, webhookSecret;

    @Autowired
    Papi(@Value("${papi.api-key}") String apiKey, @Value("${papi.webhook-secret}") String webhookSecret) {
        this(RestClient.create("https://app.papi.mg/engine/api"), apiKey, webhookSecret);
    }

    Papi(RestClient http, String apiKey, String webhookSecret) {
        this.http = http; this.apiKey = apiKey; this.webhookSecret = webhookSecret;
    }

    public boolean enabled() { return !apiKey.isBlank(); }

    /** Idempotent on the reference at Papi. */
    PaymentLink createLink(String reference, long amount, String clientName, String description, String baseUrl) {
        String back = baseUrl + "/orders/" + reference;
        JsonNode data = data(() -> http.post().uri("/payment-links").header("Token", apiKey).contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("amount", amount, "reference", reference, "clientName", clientName, "description", description,
                        "successUrl", back, "failureUrl", back, "notificationUrl", baseUrl + "/papi/notify"))
                .retrieve().body(JsonNode.class));
        return new PaymentLink(data.path("notificationToken").asString(), data.path("paymentLink").asString());
    }

    /** Polling fallback: Papi sends the webhook once, with no retry. */
    PaymentStatus status(String reference) {
        JsonNode data = data(() -> http.get().uri("/payment-links/{r}", reference).header("Token", apiKey).retrieve().body(JsonNode.class));
        try { return PaymentStatus.valueOf(data.path("paymentStatus").asString("PENDING")); }
        catch (IllegalArgumentException e) { return PaymentStatus.PENDING; }
    }

    private JsonNode data(Supplier<JsonNode> call) {
        try {
            JsonNode body = call.get();
            if (body == null || body.get("data") == null) throw new BadGatewayException("The payment provider did not answer.");
            return body.get("data");
        } catch (RestClientException e) {
            throw new BadGatewayException("The payment provider did not answer.");
        }
    }

    public boolean verify(byte[] body, String header) { return verify(body, header, TOLERANCE_SECONDS); }

    /** Header: t=unix,v1=hex HMAC-SHA256(secret, t + "." + rawBody). */
    boolean verify(byte[] body, String header, long tolerance) {
        if (header == null || webhookSecret == null || webhookSecret.isEmpty()) return false;
        String t = "", v1 = "";
        for (String item : header.split(",")) {
            String[] part = item.trim().split("=", 2);
            if (part.length == 2 && part[0].equals("t")) t = part[1];
            if (part.length == 2 && part[0].equals("v1")) v1 = part[1];
        }
        if (!t.matches("[0-9]{1,18}") || !v1.matches("[0-9a-f]{64}")) return false;
        if (tolerance > 0 && Math.abs(System.currentTimeMillis() / 1000 - Long.parseLong(t)) > tolerance) return false;
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(webhookSecret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            mac.update((t + ".").getBytes(StandardCharsets.UTF_8));
            return MessageDigest.isEqual(mac.doFinal(body), HexFormat.of().parseHex(v1));
        } catch (GeneralSecurityException e) {
            return false;
        }
    }
}
