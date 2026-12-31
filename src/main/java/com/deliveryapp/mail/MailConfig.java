package com.deliveryapp.mail;

import java.util.Map;

/** Gmail account used to send codes, read from environment variables. Nothing is stored in the project. */
public record MailConfig(String senderEmail, String appPassword) {
    public static final String SENDER_VARIABLE = "GMAIL_SENDER_EMAIL";
    public static final String PASSWORD_VARIABLE = "GMAIL_APP_PASSWORD";

    public static final String SETUP_HELP = "Email is not set up on this computer.\n\n"
            + "1. Create a Gmail App Password (Google Account > Security, 2-Step Verification must be on).\n"
            + "2. Open Command Prompt and run:\n"
            + "     setx " + SENDER_VARIABLE + " \"your-address@gmail.com\"\n"
            + "     setx " + PASSWORD_VARIABLE + " \"your 16-letter app password\"\n"
            + "3. Close the application and the terminal / VS Code completely, then start again.";

    public static MailConfig fromEnvironment(Map<String, String> env) throws MailException {
        String sender = env.getOrDefault(SENDER_VARIABLE, "").strip();
        // Google shows app passwords in groups of four; the spaces are not part of the password
        String password = env.getOrDefault(PASSWORD_VARIABLE, "").replaceAll("\\s", "");
        if (sender.isEmpty() || password.isEmpty()) {
            throw new MailException(SETUP_HELP);
        }
        return new MailConfig(sender, password);
    }

    /** Keeps the password out of any log or error text. */
    @Override
    public String toString() {
        return "MailConfig[credentials hidden]";
    }
}
