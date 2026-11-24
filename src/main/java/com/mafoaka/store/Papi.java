package com.mafoaka.store;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Map;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;

/** papi.mg hosted checkout: create a payment link, read its status back, verify webhook signatures. */
@Service
public class Papi {
    private static final long TOLERANCE_SECONDS = 300;
    private final RestClient http = RestClient.create("https://app.papi.mg/engine/api");
    private final String apiKey, webhookSecret;
    Papi(@Value("${papi.api-key}") String apiKey, @Value("${papi.webhook-secret}") String webhookSecret) {
        this.apiKey = apiKey; this.webhookSecret = webhookSecret;
    }

    boolean enabled() { return !apiKey.isBlank(); }

    /** Returns data.{paymentLink, notificationToken}. Idempotent on reference at Papi. */
    JsonNode createLink(String reference, long amount, String clientName, String description, String baseUrl) {
        String back = baseUrl + "/orders/" + reference;
        return http.post().uri("/payment-links").header("Token", apiKey).contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("amount", amount, "reference", reference, "clientName", clientName, "description", description,
                        "successUrl", back, "failureUrl", back, "notificationUrl", baseUrl + "/papi/notify"))
                .retrieve().body(JsonNode.class).get("data");
    }

    /** Polling fallback: Papi sends the webhook once, with no retry. Returns data.{linkStatus, paymentStatus}. */
    JsonNode status(String reference) {
        return http.get().uri("/payment-links/{r}", reference).header("Token", apiKey).retrieve().body(JsonNode.class).get("data");
    }

    boolean verify(byte[] body, String header) { return verify(body, header, webhookSecret, TOLERANCE_SECONDS); }

    /** Header: t=<unix>,v1=<hex HMAC-SHA256(secret, t + "." + rawBody)>. */
    static boolean verify(byte[] body, String header, String secret, long tolerance) {
        if (header == null || secret == null || secret.isEmpty()) return false;
        String t = "", v1 = "";
        for (String item : header.split(",")) {
            String[] p = item.trim().split("=", 2);
            if (p.length == 2 && p[0].equals("t")) t = p[1];
            if (p.length == 2 && p[0].equals("v1")) v1 = p[1];
        }
        if (!t.matches("[0-9]{1,18}") || !v1.matches("[0-9a-f]{64}")) return false;
        if (tolerance > 0 && Math.abs(System.currentTimeMillis() / 1000 - Long.parseLong(t)) > tolerance) return false;
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            mac.update((t + ".").getBytes(StandardCharsets.UTF_8));
            return MessageDigest.isEqual(mac.doFinal(body), HexFormat.of().parseHex(v1));
        } catch (java.security.GeneralSecurityException e) { return false; }
    }
}
