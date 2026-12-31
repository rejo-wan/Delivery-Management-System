package com.deliveryapp.mail;

/** Subject and body of the password reset message. */
public record OtpEmail(String subject, String text, String html) {
    public static final String SUBJECT = "Delivery Management System - Password Reset OTP";

    public static OtpEmail of(String userName, String code, long validMinutes, String expiresAt) {
        String name = userName == null || userName.isBlank() ? "there" : userName.strip();
        String text = "Delivery Management System\n\n"
                + "Hello " + name + ",\n\n"
                + "Your password reset OTP is: " + code + "\n\n"
                + "It expires in " + validMinutes + " minutes (at " + expiresAt + ").\n\n"
                + "Do not share this OTP with anyone. Our staff will never ask for it.\n"
                + "If you did not request a password reset, ignore this email; your password is unchanged.\n";
        String html = """
                <!DOCTYPE html>
                <html lang="en"><body style="margin:0;padding:0;background:#EEF3FF;font-family:'Segoe UI',Arial,sans-serif;">
                <table role="presentation" width="100%%" cellpadding="0" cellspacing="0" style="background:#EEF3FF;padding:28px 12px;">
                <tr><td align="center">
                  <table role="presentation" width="100%%" cellpadding="0" cellspacing="0" style="max-width:520px;background:#ffffff;border-radius:18px;overflow:hidden;">
                    <tr><td style="background:#0852F0;background-image:linear-gradient(135deg,#2A8CFF,#033FD6);padding:26px 32px;color:#ffffff;font-size:22px;font-weight:bold;">Delivery Management System</td></tr>
                    <tr><td style="padding:28px 32px 8px;color:#10215C;font-size:16px;line-height:1.6;">
                      <p style="margin:0 0 12px;">Hello <strong>%s</strong>,</p>
                      <p style="margin:0;">Use this one-time password to reset your account password:</p>
                    </td></tr>
                    <tr><td align="center" style="padding:16px 32px;">
                      <div style="display:inline-block;background:#E8F0FF;border:2px dashed #0852F0;border-radius:14px;padding:14px 28px;font-size:36px;letter-spacing:10px;font-weight:bold;color:#071552;">%s</div>
                    </td></tr>
                    <tr><td align="center" style="padding:0 32px 18px;color:#34427A;font-size:14px;">This OTP expires in <strong>%d minutes</strong> (at %s).</td></tr>
                    <tr><td style="padding:0 32px 28px;">
                      <div style="background:#FFF7E6;border:1px solid #FBD38D;border-radius:12px;padding:14px 18px;color:#7B341E;font-size:14px;line-height:1.55;">
                        <strong>Security warning:</strong> Do not share this OTP with anyone. Our staff will never ask for it.
                        If you did not request a password reset, ignore this email &mdash; your password is unchanged.
                      </div>
                    </td></tr>
                  </table>
                </td></tr></table>
                </body></html>
                """.formatted(escape(name), code, validMinutes, escape(expiresAt));
        return new OtpEmail(SUBJECT, text, html);
    }

    private static String escape(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }
}
