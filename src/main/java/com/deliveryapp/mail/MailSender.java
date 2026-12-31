package com.deliveryapp.mail;

/** Outgoing mail as the password reset needs it; tests use an in-memory implementation. */
public interface MailSender {
    /** Sends one message with an HTML body and a plain-text alternative. */
    void send(String to, String subject, String text, String html) throws MailException;

    /** Connects and signs in without sending anything; fails the same way {@link #send} would. */
    void checkConnection() throws MailException;
}
