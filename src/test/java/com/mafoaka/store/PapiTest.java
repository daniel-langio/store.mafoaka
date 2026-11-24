package com.mafoaka.store;

import static org.junit.jupiter.api.Assertions.*;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

class PapiTest {
    static final String SECRET = "pwhsec_5f1c2b7e9a0d4c3b8e6f1a2d9c7b4e0f3a6d8c1b5e9f2a7d4c0b3e6f9a1d8c2b";
    static final byte[] BODY = "{\"paymentReference\":\"PAPI-TEST-0001\",\"paymentStatus\":\"SUCCESS\",\"amount\":150000}".getBytes(StandardCharsets.UTF_8);
    static final String SIG = "t=1757750400,v1=66c446f11f07c733a8ded2580681d7e0430cc490637479178506fd2a66595d53";

    @Test void documentedVectorVerifies() {
        assertTrue(Papi.verify(BODY, SIG, SECRET, 0));
        assertFalse(Papi.verify("x".getBytes(StandardCharsets.UTF_8), SIG, SECRET, 0));
        assertFalse(Papi.verify(BODY, SIG, SECRET, 300)); // timestamp long past
        assertFalse(Papi.verify(BODY, null, SECRET, 0));
    }
}
