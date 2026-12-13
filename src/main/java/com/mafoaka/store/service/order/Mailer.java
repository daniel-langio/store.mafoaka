package com.mafoaka.store.service.order;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

/** Sends plain-text mail through the configured SMTP account. A failed mail never breaks payment handling. */
@Service
class Mailer {
    private static final Logger log = LoggerFactory.getLogger(Mailer.class);
    private final JavaMailSender sender;
    private final String from;

    Mailer(JavaMailSender sender, @Value("${spring.mail.username}") String from) { this.sender = sender; this.from = from; }

    void send(String to, String subject, String text) {
        if (from.isBlank()) { log.warn("MAIL_USER not set, email to {} not sent", to); return; }
        try {
            SimpleMailMessage message = new SimpleMailMessage();
            message.setFrom(from); message.setTo(to); message.setSubject(subject); message.setText(text);
            sender.send(message);
        } catch (MailException e) { log.error("email to {} failed", to, e); }
    }
}
