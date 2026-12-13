package com.mafoaka.store.service.order;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

class MailerTest {
    private final JavaMailSender sender = mock(JavaMailSender.class);

    @Test void sendsAPlainTextMail() {
        new Mailer(sender, "shop@x.io").send("h@x.io", "Hi", "Body");
        ArgumentCaptor<SimpleMailMessage> sent = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(sender).send(sent.capture());
        assertEquals("shop@x.io", sent.getValue().getFrom());
        assertEquals("Body", sent.getValue().getText());
    }

    @Test void sendsNothingWithoutASmtpUser() {
        new Mailer(sender, "").send("h@x.io", "Hi", "Body");
        verifyNoInteractions(sender);
    }

    @Test void neverThrowsWhenTheMailFails() {
        doThrow(new MailSendException("down")).when(sender).send(any(SimpleMailMessage.class));
        assertDoesNotThrow(() -> new Mailer(sender, "shop@x.io").send("h@x.io", "Hi", "Body"));
    }
}
