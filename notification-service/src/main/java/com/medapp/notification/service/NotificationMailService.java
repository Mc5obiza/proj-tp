package com.medapp.notification.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

@Service
public class NotificationMailService {

    private static final Logger log = LoggerFactory.getLogger(NotificationMailService.class);

    private final ObjectProvider<JavaMailSender> mailSenderProvider;
    private final boolean enabled;

    public NotificationMailService(
            ObjectProvider<JavaMailSender> mailSenderProvider,
            @Value("${notification.mail.enabled:false}") boolean enabled) {
        this.mailSenderProvider = mailSenderProvider;
        this.enabled = enabled;
    }

    public Mono<Void> send(String recipient, String subject, String body) {
        return Mono.fromRunnable(() -> {
                    if (!enabled) {
                        log.info("Simulated e-mail to {}: {} - {}", recipient, subject, body);
                        return;
                    }
                    JavaMailSender mailSender = mailSenderProvider.getIfAvailable();
                    if (mailSender == null) {
                        throw new IllegalStateException("Mail is enabled but no JavaMailSender is configured");
                    }
                    SimpleMailMessage mail = new SimpleMailMessage();
                    mail.setTo(recipient);
                    mail.setSubject(subject);
                    mail.setText(body);
                    mailSender.send(mail);
                })
                .subscribeOn(Schedulers.boundedElastic())
                .then();
    }
}