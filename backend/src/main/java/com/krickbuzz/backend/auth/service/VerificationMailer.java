package com.krickbuzz.backend.auth.service;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

/** Sends verification links using operator-supplied SMTP settings. */
@Service
public class VerificationMailer {
    private final ObjectProvider<JavaMailSender> senders;
    private final String host;
    private final String from;
    private final String baseUrl;

    public VerificationMailer(ObjectProvider<JavaMailSender> senders,
                              @Value("${spring.mail.host:}") String host,
                              @Value("${app.email-verification.from}") String from,
                              @Value("${app.email-verification.base-url}") String baseUrl) {
        this.senders = senders;
        this.host = host;
        this.from = from;
        this.baseUrl = baseUrl;
    }

    /** Delivers a link whose token stays in the browser fragment. */
    public void send(String email, String token) {
        JavaMailSender sender = senders.getIfAvailable();
        if (host.isBlank() || from.isBlank() || sender == null) throw new MailUnavailableException();
        SimpleMailMessage message = new SimpleMailMessage();
        message.setTo(email);
        message.setFrom(from);
        message.setSubject("Verify your Krickbuzz Live email");
        String origin = baseUrl.endsWith("/") ? baseUrl : baseUrl + "/";
        message.setText("Open this link to verify your email and activate your fan account:\n"
                + origin + "#verify=" + token + "\n\nThis link expires in 30 minutes. If you did not sign up, ignore this email.");
        try { sender.send(message); }
        catch (MailException error) { throw new MailUnavailableException(); }
    }

    public static class MailUnavailableException extends RuntimeException {}
}
