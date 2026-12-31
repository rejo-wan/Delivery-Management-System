package com.deliveryapp.mail;

import jakarta.mail.AuthenticationFailedException;
import jakarta.mail.Message;
import jakarta.mail.MessagingException;
import jakarta.mail.SendFailedException;
import jakarta.mail.Session;
import jakarta.mail.Transport;
import jakarta.mail.internet.AddressException;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeBodyPart;
import jakarta.mail.internet.MimeMessage;
import jakarta.mail.internet.MimeMultipart;

import java.io.UnsupportedEncodingException;
import java.net.ConnectException;
import java.net.NoRouteToHostException;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;
import java.util.Date;
import java.util.Map;
import java.util.Properties;
import java.util.function.Supplier;
import javax.net.ssl.SSLException;

/**
 * Sends mail through Gmail SMTP (smtp.gmail.com:587, STARTTLS required, authenticated). Calls block, so the
 * user interface runs them on a background thread. Credentials are read at send time and never logged.
 */
public final class EmailService implements MailSender {
    public static final String HOST = "smtp.gmail.com";
    public static final int PORT = 587;
    private static final String APP_NAME = "Delivery Management System";
    private static final String TIMEOUT_MS = "15000";

    private final String host;
    private final int port;
    private final Supplier<Map<String, String>> environment;

    public EmailService() {
        this(HOST, PORT, System::getenv);
    }

    /** Another server or environment, used by the tests with a local SMTP server. */
    public EmailService(String host, int port, Supplier<Map<String, String>> environment) {
        this.host = host;
        this.port = port;
        this.environment = environment;
    }

    private Session session() {
        Properties p = new Properties();
        p.put("mail.smtp.host", host);
        p.put("mail.smtp.port", Integer.toString(port));
        p.put("mail.smtp.auth", "true");
        p.put("mail.smtp.starttls.enable", "true");
        p.put("mail.smtp.starttls.required", "true");
        p.put("mail.smtp.ssl.checkserveridentity", "true");
        p.put("mail.smtp.ssl.protocols", "TLSv1.2 TLSv1.3");
        p.put("mail.smtp.connectiontimeout", TIMEOUT_MS);
        p.put("mail.smtp.timeout", TIMEOUT_MS);
        p.put("mail.smtp.writetimeout", TIMEOUT_MS);
        return Session.getInstance(p);
    }

    @Override
    public void checkConnection() throws MailException {
        MailConfig config = MailConfig.fromEnvironment(environment.get());
        try (Transport transport = session().getTransport("smtp")) {
            transport.connect(host, port, config.senderEmail(), config.appPassword());
        } catch (MessagingException e) {
            throw describe(e);
        }
    }

    @Override
    public void send(String to, String subject, String text, String html) throws MailException {
        MailConfig config = MailConfig.fromEnvironment(environment.get());
        Session session = session();
        try {
            MimeMessage message = new MimeMessage(session);
            message.setFrom(new InternetAddress(config.senderEmail(), APP_NAME, "UTF-8"));
            message.setRecipient(Message.RecipientType.TO, new InternetAddress(to, true));
            message.setSubject(subject, "UTF-8");
            message.setSentDate(new Date());
            MimeBodyPart plain = new MimeBodyPart();
            plain.setText(text, "UTF-8", "plain");
            MimeBodyPart rich = new MimeBodyPart();
            rich.setText(html, "UTF-8", "html");
            message.setContent(new MimeMultipart("alternative", plain, rich));
            message.saveChanges();
            try (Transport transport = session.getTransport("smtp")) {
                transport.connect(host, port, config.senderEmail(), config.appPassword());
                transport.sendMessage(message, message.getAllRecipients());
            }
        } catch (AddressException e) {
            throw new MailException("The email address is not valid.");
        } catch (MessagingException e) {
            throw describe(e);
        } catch (UnsupportedEncodingException e) {
            throw new MailException("The email could not be prepared.");
        }
    }

    /** Maps library errors to fixed messages; server text is deliberately not passed through. */
    static MailException describe(MessagingException e) {
        if (e instanceof AuthenticationFailedException) {
            return new MailException("Gmail rejected the sign-in. Check that " + MailConfig.SENDER_VARIABLE
                    + " is the full Gmail address and " + MailConfig.PASSWORD_VARIABLE
                    + " is a current App Password (not your normal password).");
        }
        for (Throwable t = e; t != null; t = t.getCause()) {
            if (t instanceof UnknownHostException || t instanceof NoRouteToHostException) {
                return new MailException("No internet connection. Connect to the internet and try again.");
            }
            if (t instanceof SocketTimeoutException) {
                return new MailException("The mail server took too long to answer (timeout). Please try again.");
            }
            if (t instanceof ConnectException) {
                return new MailException("Could not connect to the mail server. Check your internet connection "
                        + "or firewall (port 587) and try again.");
            }
            if (t instanceof SSLException) {
                return new MailException("A secure connection to the mail server could not be made. "
                        + "Check the computer's date and any antivirus mail scanning.");
            }
        }
        if (e instanceof SendFailedException) {
            return new MailException("The mail server did not accept the recipient address.");
        }
        return new MailException("The email could not be sent. Please check your connection and try again.");
    }
}
