package com.krickbuzz.backend.push;

import java.util.Base64;
import java.util.UUID;
import com.krickbuzz.backend.auth.entity.UserAccount;
import com.krickbuzz.backend.auth.repository.UserRepository;
import com.krickbuzz.backend.push.repository.PushSubscriptionRepository;
import com.krickbuzz.backend.push.service.PushSender;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {"JWT_SECRET=test-only-jwt-secret-32-bytes-minimum-123456",
        "match.simulator.enabled=false", "ai.commentary.enabled=false",
        "spring.datasource.url=jdbc:mysql://127.0.0.1:3306/krickbuzz_push_test?createDatabaseIfNotExist=true"})
@AutoConfigureMockMvc
class PushIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired UserRepository users;
    @Autowired PushSubscriptionRepository subscriptions;
    @Autowired PasswordEncoder passwords;
    @MockitoBean PushSender sender;

    /** Keeps configuration public but prevents anonymous subscriptions. */
    @Test
    void configIsPublicAndSubscriptionNeedsAccount() throws Exception {
        when(sender.publicKey()).thenReturn("");
        mvc.perform(get("/api/push/config")).andExpect(status().isOk())
                .andExpect(jsonPath("$.enabled").isBoolean());
        mvc.perform(post("/api/push/subscriptions").contentType(MediaType.APPLICATION_JSON)
                .content(subscriptionJson())).andExpect(status().isUnauthorized());
    }

    /** Allows the owner to remove a subscription while another fan cannot. */
    @Test
    void subscriptionIsAccountOwned() throws Exception {
        when(sender.enabled()).thenReturn(true);
        UserAccount owner = users.save(new UserAccount("push-" + UUID.randomUUID() + "@example.test",
                passwords.encode("test-password"), "Owner"));
        UserAccount other = users.save(new UserAccount("push-" + UUID.randomUUID() + "@example.test",
                passwords.encode("test-password"), "Other"));
        String endpoint = "https://fcm.googleapis.com/fcm/send/integration-test";
        try {
            mvc.perform(post("/api/push/subscriptions").with(jwt().jwt(value -> value.subject(owner.getId().toString())))
                    .contentType(MediaType.APPLICATION_JSON).content(subscriptionJson()))
                    .andExpect(status().isCreated());
            assertEquals(1, subscriptions.findAllByUserId(owner.getId()).size());
            String remove = "{\"endpoint\":\"" + endpoint + "\"}";
            mvc.perform(post("/api/push/subscriptions/remove").with(jwt().jwt(value -> value.subject(other.getId().toString())))
                    .contentType(MediaType.APPLICATION_JSON).content(remove)).andExpect(status().isNoContent());
            assertEquals(1, subscriptions.findAllByUserId(owner.getId()).size());
            mvc.perform(post("/api/push/subscriptions/remove").with(jwt().jwt(value -> value.subject(owner.getId().toString())))
                    .contentType(MediaType.APPLICATION_JSON).content(remove)).andExpect(status().isNoContent());
            assertEquals(0, subscriptions.findAllByUserId(owner.getId()).size());
        } finally {
            subscriptions.findAllByUserId(owner.getId()).forEach(subscriptions::delete);
            users.delete(owner);
            users.delete(other);
        }
    }

    /** Supplies valid browser key lengths without using an external push service. */
    private String subscriptionJson() {
        byte[] key = new byte[65]; key[0] = 4;
        Base64.Encoder encoder = Base64.getUrlEncoder().withoutPadding();
        return "{\"endpoint\":\"https://fcm.googleapis.com/fcm/send/integration-test\",\"keys\":{\"p256dh\":\""
                + encoder.encodeToString(key) + "\",\"auth\":\"" + encoder.encodeToString(new byte[16]) + "\"}}";
    }
}
