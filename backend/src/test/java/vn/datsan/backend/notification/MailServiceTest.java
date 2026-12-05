package vn.datsan.backend.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.support.StaticListableBeanFactory;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

import vn.datsan.backend.notification.service.MailService;

class MailServiceTest {
    private final JavaMailSender sender = mock(JavaMailSender.class);

    @Test
    void blankHostOnlyLogsEvenWhenSpringCreatedASender() {
        mail("", "", "").send("a@example.org", "Tiêu đề", "Nội dung");

        verifyNoInteractions(sender);
    }

    @Test
    void sendsFromTheGmailAccountWhenNoSenderIsConfigured() {
        mail("smtp.gmail.com", "datsan.demo@gmail.com", "").send("a@example.org", "Xác thực email", "Link");

        SimpleMailMessage sent = sent();
        assertThat(sent.getFrom()).isEqualTo("DatSan <datsan.demo@gmail.com>");
        assertThat(sent.getTo()).containsExactly("a@example.org");
        assertThat(sent.getSubject()).isEqualTo("Xác thực email");
        assertThat(sent.getText()).isEqualTo("Link");
    }

    @Test
    void configuredSenderWins() {
        mail("smtp.gmail.com", "datsan.demo@gmail.com", "Đặt Sân <alias@gmail.com>").send("a@example.org", "S", "B");

        assertThat(sent().getFrom()).isEqualTo("Đặt Sân <alias@gmail.com>");
    }

    @Test
    void smtpFailureDoesNotBreakTheCaller() {
        doThrow(new MailSendException("535 Username and Password not accepted")).when(sender).send(any(SimpleMailMessage.class));

        assertThatCode(() -> mail("smtp.gmail.com", "x@gmail.com", "").send("a@example.org", "S", "B"))
            .doesNotThrowAnyException();
    }

    private MailService mail(String host, String username, String from) {
        StaticListableBeanFactory beans = new StaticListableBeanFactory();
        beans.addBean("mailSender", sender);
        ObjectProvider<JavaMailSender> provider = beans.getBeanProvider(JavaMailSender.class);
        return new MailService(provider, host, username, from);
    }

    private SimpleMailMessage sent() {
        ArgumentCaptor<SimpleMailMessage> message = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(sender).send(message.capture());
        return message.getValue();
    }
}
