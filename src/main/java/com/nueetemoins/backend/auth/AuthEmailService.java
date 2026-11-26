package com.nueetemoins.backend.auth;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.springframework.web.util.HtmlUtils;

import tools.jackson.databind.JsonNode;

import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuthEmailService {
    private static final String DEFAULT_LANG = "fr";

    private record Texts(String hello, String resetSubject, String resetIntro, String verifySubject,
                         String verifyIntro, String signinSubject, String signinIntro,
                         String button, String expires, String ignore) {}

    private static final Map<String, Texts> TEXTS = Map.of(
        "fr", new Texts("Bonjour", "Réinitialisation de ton mot de passe",
            "Nous avons reçu une demande de réinitialisation de ton mot de passe. Clique sur le bouton ci-dessous pour en choisir un nouveau.",
            "Confirme ton adresse email", "Clique sur le bouton ci-dessous pour confirmer ton adresse email.",
            "Ton lien de connexion", "Clique sur le bouton ci-dessous pour te connecter.",
            "Continuer", "Ce lien expire dans %d minutes.",
            "Si tu n'es pas à l'origine de cette demande, tu peux ignorer cet email."),
        "en", new Texts("Hello", "Reset your password",
            "We received a request to reset your password. Click the button below to choose a new one.",
            "Confirm your email address", "Click the button below to confirm your email address.",
            "Your sign-in link", "Click the button below to sign in.",
            "Continue", "This link expires in %d minutes.",
            "If you didn't request this, you can safely ignore this email."),
        "es", new Texts("Hola", "Restablece tu contraseña",
            "Hemos recibido una solicitud para restablecer tu contraseña. Haz clic en el botón de abajo para elegir una nueva.",
            "Confirma tu correo electrónico", "Haz clic en el botón de abajo para confirmar tu correo electrónico.",
            "Tu enlace de acceso", "Haz clic en el botón de abajo para iniciar sesión.",
            "Continuar", "Este enlace caduca en %d minutos.",
            "Si no has hecho esta solicitud, puedes ignorar este correo."),
        "de", new Texts("Hallo", "Passwort zurücksetzen",
            "Wir haben eine Anfrage zum Zurücksetzen deines Passworts erhalten. Klicke auf die Schaltfläche unten, um ein neues zu wählen.",
            "Bestätige deine E-Mail-Adresse", "Klicke auf die Schaltfläche unten, um deine E-Mail-Adresse zu bestätigen.",
            "Dein Anmeldelink", "Klicke auf die Schaltfläche unten, um dich anzumelden.",
            "Weiter", "Dieser Link läuft in %d Minuten ab.",
            "Wenn du das nicht angefordert hast, kannst du diese E-Mail ignorieren."));

    private final JavaMailSender mailSender;
    private final JdbcTemplate jdbc;

    @Value("${spring.mail.username}")
    private String from;
    @Value("${app.name}")
    private String appName;

    public void sendLink(JsonNode user, JsonNode data) throws Exception {
        String email = user.path("email").asString();
        String linkUrl = data.path("link_url").asString();
        String linkType = data.path("link_type").asString();
        Texts t = TEXTS.get(languageOf(user));

        String subject;
        String intro;
        switch (linkType) {
            case "forget-password" -> { subject = t.resetSubject(); intro = t.resetIntro(); }
            case "email-verification" -> { subject = t.verifySubject(); intro = t.verifyIntro(); }
            default -> { subject = t.signinSubject(); intro = t.signinIntro(); }
        }

        String name = user.path("name").asString("");
        String hello = name.isBlank() ? t.hello() + "," : t.hello() + " " + HtmlUtils.htmlEscape(name) + ",";

        String html = """
            <div style="font-family:system-ui,sans-serif;max-width:480px;margin:auto;color:#222">
              <h2>%s</h2>
              <p>%s</p>
              <p>%s</p>
              <p style="margin:28px 0"><a href="%s"
                 style="background:#6366f1;color:#fff;padding:12px 22px;border-radius:8px;text-decoration:none;font-weight:600">%s</a></p>
              <p style="color:#666;font-size:13px">%s</p>
              <p style="color:#666;font-size:13px">%s</p>
            </div>""".formatted(HtmlUtils.htmlEscape(appName), hello, intro,
                HtmlUtils.htmlEscape(linkUrl), t.button(), expiryLine(t, data), t.ignore());

        MimeMessage msg = mailSender.createMimeMessage();
        MimeMessageHelper helper = new MimeMessageHelper(msg, "UTF-8");
        helper.setFrom(from, appName);
        helper.setTo(email);
        helper.setSubject(subject);
        helper.setText(html, true);
        mailSender.send(msg);
        log.info("Email '{}' envoyé à {} en {}", linkType, email, languageOf(user));
    }

    private String expiryLine(Texts t, JsonNode data) {
        try {
            long min = Duration.between(Instant.now(), Instant.parse(data.path("expires_at").asString())).toMinutes();
            return t.expires().formatted(Math.max(1, min));
        } catch (Exception e) {
            return "";
        }
    }

    /** Langue du profil, sinon français. */
    private String languageOf(JsonNode user) {
        try {
            String id = user.path("id").asString(null);
            if (id == null) {
                // Le payload d'exemple de send.magic_link ne contient que l'email
                List<String> ids = jdbc.queryForList(
                    "SELECT id::text FROM neon_auth.\"user\" WHERE email = ?", String.class,
                    user.path("email").asString());
                id = ids.isEmpty() ? null : ids.get(0);
            }
            if (id != null) {
                List<String> langs = jdbc.queryForList(
                    "SELECT language FROM profiles WHERE user_id = ?", String.class, id);
                if (!langs.isEmpty() && TEXTS.containsKey(langs.get(0))) return langs.get(0);
            }
        } catch (Exception e) {
            log.warn("Langue introuvable pour l'email d'auth : {}", e.getMessage());
        }
        return DEFAULT_LANG;
    }
}