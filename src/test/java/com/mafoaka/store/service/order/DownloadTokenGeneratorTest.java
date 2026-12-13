package com.mafoaka.store.service.order;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class DownloadTokenGeneratorTest {
    @Test void generatesDistinct64HexCharacterTokens() {
        var generator = new DownloadTokenGenerator();
        String token = generator.next();
        assertTrue(token.matches("[0-9a-f]{64}"));
        assertNotEquals(token, generator.next());
    }
}
