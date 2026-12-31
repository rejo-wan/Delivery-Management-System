package com.deliveryapp.mail;

/** A mail problem described in words that are safe to show on screen (never contains credentials). */
public final class MailException extends Exception {
    private static final long serialVersionUID = 1L;

    public MailException(String message) {
        super(message);
    }
}
