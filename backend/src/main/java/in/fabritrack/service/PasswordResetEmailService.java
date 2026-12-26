package in.fabritrack.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Service
public class PasswordResetEmailService {
    private final JavaMailSender mailSender;
    private final String from;
    private final String publicUrl;

    public PasswordResetEmailService(JavaMailSender mailSender,
            @Value("${fabritrack.mail.from:}") String from,
            @Value("${fabritrack.public-url}") String publicUrl) {
        this.mailSender = mailSender;
        this.from = from;
        this.publicUrl = publicUrl;
    }

    public void send(String email, String token) {
        if (from == null || from.isBlank()) {
            throw new IllegalStateException("MAIL_FROM is not configured");
        }
        String link = publicUrl.replaceAll("/+$", "") + "/customer.html?resetToken=" + token;
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(from);
        message.setTo(email);
        message.setSubject("Reset your FabriTrack password");
        message.setText("We received a request to reset your FabriTrack customer account password.\n\n"
                + "Use this secure link within 30 minutes:\n" + link
                + "\n\nIf you did not request this, you can ignore this email. "
                + "Your password will not change unless the link is used.");
        mailSender.send(message);
    }
}