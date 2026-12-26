package com.krickbuzz.backend.push.service;

import com.krickbuzz.backend.push.entity.PushSubscription;

/** Sends a wicket notification through a browser push service. */
public interface PushSender {
    enum Result { SENT, EXPIRED, FAILED }
    Result send(PushSubscription subscription, String payload);
    boolean enabled();
    String publicKey();
}
