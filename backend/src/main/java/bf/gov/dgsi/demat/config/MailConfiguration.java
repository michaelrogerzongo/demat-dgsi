package bf.gov.dgsi.demat.config;

import bf.gov.dgsi.demat.service.EmailSender;
import bf.gov.dgsi.demat.service.LogEmailSender;
import bf.gov.dgsi.demat.service.SmtpEmailSender;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.mail.javamail.JavaMailSender;

@Configuration
public class MailConfiguration {

    @Bean
    @ConditionalOnProperty(name = "spring.mail.host")
    public EmailSender smtpEmailSender(JavaMailSender mailSender,
                                        @Value("${demat.mail.from:no-reply@demat.bf}") String from) {
        return new SmtpEmailSender(mailSender, from);
    }

    @Bean
    @ConditionalOnMissingBean(EmailSender.class)
    public EmailSender logEmailSender() {
        return new LogEmailSender();
    }
}
