package com.medapp.notification.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.boot.actuate.autoconfigure.mail.MailHealthContributorAutoConfiguration;
import org.springframework.boot.actuate.health.Status;
import org.springframework.boot.actuate.mail.MailHealthIndicator;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.autoconfigure.mail.MailSenderAutoConfiguration;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

class MailHealthConfigurationTest {

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withInitializer(new ConfigDataApplicationContextInitializer())
            .withConfiguration(AutoConfigurations.of(
                    MailSenderAutoConfiguration.class,
                    MailHealthContributorAutoConfiguration.class))
            .withPropertyValues(
                    "spring.mail.host=127.0.0.1",
                    "spring.mail.port=1",
                    "spring.mail.properties.mail.smtp.connectiontimeout=500");

    @Test
    void simulatedEmailDoesNotCreateMailHealthIndicator() {
        contextRunner.withPropertyValues("notification.mail.enabled=false").run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context).doesNotHaveBean(MailHealthIndicator.class);
        });
    }

    @Test
    void enabledEmailReportsUnavailableSmtpAsDown() {
        contextRunner.withPropertyValues("notification.mail.enabled=true").run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context).hasSingleBean(MailHealthIndicator.class);
            assertThat(context.getBean(MailHealthIndicator.class).health().getStatus())
                    .isEqualTo(Status.DOWN);
        });
    }
}