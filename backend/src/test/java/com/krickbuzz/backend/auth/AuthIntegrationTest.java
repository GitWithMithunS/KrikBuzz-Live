package com.krickbuzz.backend.auth;

import com.krickbuzz.backend.auth.entity.UserAccount;
import com.krickbuzz.backend.auth.repository.UserRepository;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.mockito.ArgumentCaptor;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest(properties = {"JWT_SECRET=test-only-jwt-secret-32-bytes-minimum-123456", "match.simulator.enabled=false", "ai.commentary.enabled=false", "SMTP_HOST=mail.test", "SMTP_FROM=verify@example.test"})
@AutoConfigureMockMvc
class AuthIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired UserRepository users;
    @Autowired PasswordEncoder passwords;
    @MockitoBean JavaMailSender mailSender;

    /** Allows both standard local Vite origins to submit browser requests. */
    @Test
    void localViteOriginsPassCorsPreflight() throws Exception {
        for (String origin : new String[] {"http://localhost:5173", "http://127.0.0.1:5173"}) {
            mvc.perform(options("/api/auth/signup").header("Origin", origin)
                    .header("Access-Control-Request-Method", "POST"))
                    .andExpect(status().isOk())
                    .andExpect(header().string("Access-Control-Allow-Origin", origin));
        }
    }

    @Test
    void healthHasExactRequiredPayload() throws Exception {
        mvc.perform(get("/api/health")).andExpect(status().isOk())
                .andExpect(content().json("{\"status\":\"ok\"}", true));
    }

    @Test
    void signupRequiresEmailLinkBeforeLogin() throws Exception {
        String email = "fan-" + UUID.randomUUID() + "@example.test";
        String body = "{\"email\":\"" + email + "\",\"password\":\"correct-password\",\"name\":\"Fan\"}";
        mvc.perform(post("/api/auth/signup").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isAccepted()).andExpect(jsonPath("$.message").isString())
                .andExpect(jsonPath("$.token").doesNotExist());
        assertTrue(users.findByEmail(email).isEmpty());
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"password\":\"correct-password\"}"))
                .andExpect(status().isUnauthorized());
        ArgumentCaptor<SimpleMailMessage> sent = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(sent.capture());
        String mailText = sent.getValue().getText();
        assertNotNull(mailText);
        String linkToken = mailText.split("#verify=")[1].substring(0, 64);
        String response = mvc.perform(post("/api/auth/verify-email").contentType(MediaType.APPLICATION_JSON)
                .content("{\"token\":\"" + linkToken + "\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.user.role").value("FAN"))
                .andExpect(jsonPath("$.token").isString()).andReturn().getResponse().getContentAsString();
        mvc.perform(post("/api/auth/verify-email").contentType(MediaType.APPLICATION_JSON)
                .content("{\"token\":\"" + linkToken + "\"}"))
                .andExpect(status().isBadRequest());
        String token = json.readTree(response).get("token").asText();
        UserAccount saved = users.findByEmail(email).orElseThrow();
        assertNotEquals("correct-password", saved.getPasswordHash());
        assertTrue(passwords.matches("correct-password", saved.getPasswordHash()));
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"password\":\"correct-password\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.token").isString());
        mvc.perform(post("/api/matches/demo/simulate").header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
    }

    @Test
    void invalidLoginAndMissingBearerAreRejected() throws Exception {
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"none@example.test\",\"password\":\"wrong\"}"))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/matches/demo/predictions").contentType(MediaType.APPLICATION_JSON)
                .content("{}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
        mvc.perform(post("/api/matches/demo/predictions").header("Authorization", "Bearer invalid")
                .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void swaggerDescriptionIsPublic() throws Exception {
        mvc.perform(get("/v3/api-docs")).andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/health']").exists());
    }
}
