package com.krickbuzz.backend.push.service;

import java.util.Base64;
import com.interaso.webpush.VapidKeys;
import com.interaso.webpush.WebPush;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class WebPushSenderTest {
    /** Keeps the service disabled until all three VAPID settings are supplied. */
    @Test
    void isDisabledWithoutKeys() {
        WebPushSender sender = new WebPushSender("", "", "");
        assertFalse(sender.enabled());
        assertEquals("", sender.publicKey());
    }

    /** Generated environment values can be parsed and used to encrypt a payload. */
    @Test
    void generatedKeysEncryptBrowserPayload() {
        VapidKeys keys = VapidKeys.generate();
        VapidKeys browser = VapidKeys.generate();
        Base64.Encoder encoder = Base64.getUrlEncoder().withoutPadding();
        String publicKey = encoder.encodeToString(keys.getApplicationServerKey());
        String privateKey = encoder.encodeToString(PushKeyGenerator.privateKeyBytes(keys));
        WebPushSender sender = new WebPushSender(publicKey, privateKey, "mailto:operator@example.com");
        assertTrue(sender.enabled());
        assertEquals(publicKey, sender.publicKey());
        WebPush push = new WebPush("mailto:operator@example.com", VapidKeys.fromUncompressedBytes(publicKey, privateKey));
        assertTrue(push.getBody("Wicket".getBytes(), browser.getApplicationServerKey(), new byte[16]).length > 0);
    }
}
