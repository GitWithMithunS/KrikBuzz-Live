package com.krickbuzz.backend.push.service;

import java.util.Base64;
import java.util.Arrays;
import com.interaso.webpush.VapidKeys;

/** One-time local utility for producing VAPID environment variable values. */
public final class PushKeyGenerator {
    private PushKeyGenerator() {}

    /** Prints a new key pair to the operator's terminal; never call this at server startup. */
    public static void main(String[] args) {
        VapidKeys keys = VapidKeys.generate();
        Base64.Encoder encoder = Base64.getUrlEncoder().withoutPadding();
        System.out.println("PUSH_VAPID_PUBLIC_KEY=" + encoder.encodeToString(keys.getApplicationServerKey()));
        byte[] privateKey = privateKeyBytes(keys);
        System.out.println("PUSH_VAPID_PRIVATE_KEY=" + encoder.encodeToString(privateKey));
        Arrays.fill(privateKey, (byte) 0);
    }

    /** Preserves the sign byte expected by the push library's BigInteger decoder. */
    static byte[] privateKeyBytes(VapidKeys keys) {
        return keys.getPrivateKey().getS().toByteArray();
    }
}
