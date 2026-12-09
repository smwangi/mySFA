package com.samwan.mysfa.notifications.infrastructure;

import com.samwan.mysfa.notifications.application.EmailSender;
import com.samwan.mysfa.notifications.application.NotificationProperties;
import jakarta.mail.MessagingException;
import java.lang.reflect.Method;
import org.springframework.mail.MailAuthenticationException;
import org.springframework.mail.MailException;
import org.springframework.mail.MailParseException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

/**
 * Sends through the SMTP server in {@code spring.mail.*}. A 5xx reply is permanent; connection
 * problems, 4xx replies and authentication failures (fixable in configuration) are retried.
 */
@Component
class SmtpEmailSender implements EmailSender {

    private final JavaMailSender mail;
    private final NotificationProperties properties;

    SmtpEmailSender(JavaMailSender mail, NotificationProperties properties) {
        this.mail = mail;
        this.properties = properties;
    }

    @Override
    public Result send(String to, String subject, String body) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(properties.from());
        message.setTo(to);
        message.setSubject(subject);
        message.setText(body);
        try {
            mail.send(message);
            // JavaMail returns normally only when the server accepted the message (250).
            return Result.accepted("250", "Accepted by the mail server");
        } catch (MailParseException e) {
            return Result.failed(true, null, describe(e));
        } catch (MailAuthenticationException e) {
            return Result.failed(false, null, describe(e));
        } catch (MailException e) {
            Integer code = replyCode(e);
            return Result.failed(code != null && code >= 500, code == null ? null : code.toString(), describe(e));
        }
    }

    /** The SMTP reply code carried by Angus Mail's exceptions ({@code getReturnCode()}), if any. */
    private static Integer replyCode(Throwable e) {
        Throwable t = e;
        for (int depth = 0; t != null && depth < 10; depth++, t = next(t)) {
            try {
                Method m = t.getClass().getMethod("getReturnCode");
                if (m.invoke(t) instanceof Integer code && code > 0) {
                    return code;
                }
            } catch (ReflectiveOperationException ignored) {
                // not an SMTP exception
            }
        }
        return null;
    }

    private static Throwable next(Throwable t) {
        if (t instanceof MessagingException m && m.getNextException() != null) {
            return m.getNextException();
        }
        if (t instanceof org.springframework.mail.MailSendException s && !s.getFailedMessages().isEmpty()) {
            Exception first = s.getFailedMessages().values().iterator().next();
            return first == t ? null : first;
        }
        return t.getCause() == t ? null : t.getCause();
    }

    private static String describe(Exception e) {
        Throwable root = e;
        while (root.getCause() != null && root.getCause() != root) {
            root = root.getCause();
        }
        String text = e.getMessage();
        return root == e || root.getMessage() == null ? text : text + " (" + root.getMessage() + ")";
    }
}
