package com.krickbuzz.backend.push.service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Base64;
import java.util.Map;
import com.interaso.webpush.VapidKeys;
import com.interaso.webpush.WebPush;
import com.krickbuzz.backend.push.entity.PushSubscription;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Encrypts Web Push payloads and sends them using a bounded JDK HTTP client. */
@Component
public class WebPushSender implements PushSender {
    private static final Logger log = LoggerFactory.getLogger(WebPushSender.class);
    private final HttpClient client = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(3)).followRedirects(HttpClient.Redirect.NEVER).build();
    private final WebPush webPush;
    private final String publicKey;

    public WebPushSender(@Value("${PUSH_VAPID_PUBLIC_KEY:}") String publicKey,
                         @Value("${PUSH_VAPID_PRIVATE_KEY:}") String privateKey,
                         @Value("${PUSH_VAPID_SUBJECT:}") String subject) {
        boolean configured = !publicKey.isBlank() && !privateKey.isBlank() && !subject.isBlank();
        if (!configured) {
            this.webPush = null;
            this.publicKey = "";
            return;
        }
        if (!subject.startsWith("mailto:") && !subject.startsWith("https://"))
            throw new IllegalArgumentException("PUSH_VAPID_SUBJECT must be a mailto: or https: URI");
        VapidKeys keys = VapidKeys.fromUncompressedBytes(publicKey, privateKey);
        this.webPush = new WebPush(subject, keys);
        this.publicKey = Base64.getUrlEncoder().withoutPadding().encodeToString(keys.getApplicationServerKey());
    }

    /** Sends one encrypted payload without following redirects to an arbitrary host. */
    @Override
    public Result send(PushSubscription subscription, String payload) {
        if (!enabled()) return Result.FAILED;
        try {
            String endpoint = subscription.getEndpoint();
            byte[] body = webPush.getBody(payload.getBytes(java.nio.charset.StandardCharsets.UTF_8),
                    Base64.getUrlDecoder().decode(subscription.getP256dh()),
                    Base64.getUrlDecoder().decode(subscription.getAuthSecret()));
            HttpRequest.Builder request = HttpRequest.newBuilder(URI.create(endpoint))
                    .timeout(Duration.ofSeconds(10)).POST(HttpRequest.BodyPublishers.ofByteArray(body));
            for (Map.Entry<String, String> header : webPush.getHeaders(endpoint, 120, null, null).entrySet())
                request.header(header.getKey(), header.getValue());
            HttpResponse<Void> response = client.send(request.build(), HttpResponse.BodyHandlers.discarding());
            int status = response.statusCode();
            if (status >= 200 && status < 300) return Result.SENT;
            if (status == 404 || status == 410) return Result.EXPIRED;
            log.warn("Wicket push rejected with status {}", status);
        } catch (Exception error) {
            log.warn("Wicket push delivery failed: {}", error.getClass().getSimpleName());
        }
        return Result.FAILED;
    }

    /** Reports whether all operator supplied VAPID settings are available. */
    @Override public boolean enabled() { return webPush != null; }
    /** Returns only the public application-server key. */
    @Override public String publicKey() { return publicKey; }
}
