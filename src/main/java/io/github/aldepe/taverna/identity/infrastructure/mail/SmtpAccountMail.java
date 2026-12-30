package io.github.aldepe.taverna.identity.infrastructure.mail;

import io.github.aldepe.taverna.identity.application.AccountMailPort;
import io.github.aldepe.taverna.identity.domain.AccountProblem;
import io.github.aldepe.taverna.identity.domain.EmailAddress;
import io.github.aldepe.taverna.platform.WebAddress;
import io.github.aldepe.taverna.shared.RefusedException;
import jakarta.mail.MessagingException;
import java.io.IOException;
import java.io.UnsupportedEncodingException;
import java.nio.charset.StandardCharsets;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.core.io.Resource;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Component;

/**
 * Writes the messages, which are in Spanish like the web. Nothing that a person has typed appears in them. Without an
 * address to send them from, Taverna does not send any.
 */
@Component
@ConditionalOnExpression("!'${taverna.mail-from:}'.isEmpty()")
final class SmtpAccountMail implements AccountMailPort {

    private static final String IGNORE_IT = "Si no has sido tú, no hagas nada: sin abrir el enlace no pasa nada.";

    private final JavaMailSender server;
    private final WebAddress web;
    private final String from;
    private final String template;

    SmtpAccountMail(
            JavaMailSender server,
            WebAddress web,
            @Value("${taverna.mail-from}") String from,
            @Value("classpath:mail/message.html") Resource template)
            throws IOException {
        this.server = server;
        this.web = web;
        this.from = from;
        this.template = template.getContentAsString(StandardCharsets.UTF_8);
    }

    @Override
    public void sendLinkToCreateAccount(EmailAddress to, String secret, String invitation) {
        send(
                to,
                new Message(
                        "Termina de crear tu cuenta",
                        "Alguien ha pedido una cuenta de Taverna con este correo. Abre el enlace para elegir tu nombre"
                                + " y tu contraseña.",
                        "Crear mi cuenta",
                        web.createAccount(secret, invitation),
                        "El enlace funciona una sola vez y caduca en una hora. " + IGNORE_IT));
    }

    @Override
    public void sayThereIsAnAccountAlready(EmailAddress to, String invitation) {
        send(
                to,
                new Message(
                        "Ya tienes una cuenta",
                        "Alguien ha pedido una cuenta de Taverna con este correo, pero ya tienes una. Entra con ella."
                                + " Si no recuerdas la contraseña, puedes cambiarla desde la misma pantalla.",
                        "Entrar en Taverna",
                        invitation == null ? web.signIn() : web.join(invitation),
                        "Si no has sido tú, no hagas nada: tu cuenta sigue igual."));
    }

    @Override
    public void sendLinkToResetPassword(EmailAddress to, String secret) {
        send(
                to,
                new Message(
                        "Cambia tu contraseña",
                        "Alguien ha dicho que no recuerda la contraseña de esta cuenta de Taverna. Abre el enlace para"
                                + " elegir otra.",
                        "Elegir otra contraseña",
                        web.resetPassword(secret),
                        "El enlace funciona una sola vez y caduca en una hora. " + IGNORE_IT));
    }

    private void send(EmailAddress to, Message message) {
        try {
            var mail = server.createMimeMessage();
            var parts = new MimeMessageHelper(mail, true, StandardCharsets.UTF_8.name());
            parts.setFrom(from, "Taverna");
            parts.setTo(to.value());
            parts.setSubject(message.title());
            parts.setText(message.asText(), message.asHtml(template));
            server.send(mail);
        } catch (MessagingException | MailException | UnsupportedEncodingException error) {
            throw new RefusedException(AccountProblem.MAIL_NOT_SENT, error);
        }
    }

    private record Message(String title, String text, String button, String link, String note) {

        String asText() {
            return String.join("\n\n", title, text, link, note);
        }

        String asHtml(String template) {
            return template.replace("{{title}}", title)
                    .replace("{{text}}", text)
                    .replace("{{button}}", button)
                    .replace("{{link}}", link)
                    .replace("{{note}}", note);
        }
    }
}
