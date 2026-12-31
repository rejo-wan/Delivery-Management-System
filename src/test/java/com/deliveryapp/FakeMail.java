package com.deliveryapp;

import com.deliveryapp.mail.MailException;
import com.deliveryapp.mail.MailSender;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Keeps the last message instead of sending it. */
final class FakeMail implements MailSender {
    String to;
    String subject;
    String text;
    String html;
    String failure;
    int sent;
    int checks;

    @Override
    public void send(String to, String subject, String text, String html) throws MailException {
        if (failure != null) {
            throw new MailException(failure);
        }
        this.to = to;
        this.subject = subject;
        this.text = text;
        this.html = html;
        sent++;
    }

    @Override
    public void checkConnection() throws MailException {
        if (failure != null) {
            throw new MailException(failure);
        }
        checks++;
    }

    String code() {
        Matcher m = Pattern.compile("OTP is: ([0-9]{6})").matcher(text);
        if (!m.find()) {
            throw new AssertionError("no code in the message");
        }
        return m.group(1);
    }
}
