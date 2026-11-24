package com.mafoaka.store;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

/** Sends plain-text mail through the configured SMTP account (Gmail by default). Never throws: a failed mail must not break payment handling. */
@Service
class Mailer {
    private static final Logger log = LoggerFactory.getLogger(Mailer.class);
    private final JavaMailSender sender;
    private final String from;

    Mailer(JavaMailSender sender, @Value("${spring.mail.username}") String from) { this.sender = sender; this.from = from; }

    void send(String to, String subject, String text) {
        if (from.isBlank()) { log.warn("MAIL_USER not set, email to {} not sent", to); return; }
        try {
            SimpleMailMessage m = new SimpleMailMessage();
            m.setFrom(from); m.setTo(to); m.setSubject(subject); m.setText(text);
            sender.send(m);
        } catch (RuntimeException e) { log.error("email to {} failed", to, e); }
    }
}
