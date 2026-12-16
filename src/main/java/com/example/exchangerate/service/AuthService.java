package com.example.exchangerate.service;

import java.util.Optional;
import java.util.UUID;
import java.util.Map;
import java.time.Duration;
import java.time.Instant;
import java.security.SecureRandom;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.util.StringUtils;
import org.springframework.stereotype.Service;

import com.example.exchangerate.entity.Subscriber;
import com.example.exchangerate.repository.AlertNotificationRepository;
import com.example.exchangerate.repository.RateAlertRepository;
import com.example.exchangerate.repository.SubscriberRepository;

@Service
public class AuthService {
    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder();
    private final ConcurrentHashMap<String, UUID> sessions = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, PasswordResetChallenge> passwordResetChallenges =
            new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, PasswordResetGrant> passwordResetGrants =
            new ConcurrentHashMap<>();
    private final SecureRandom secureRandom = new SecureRandom();

    private static final Duration RESET_CODE_TTL = Duration.ofMinutes(10);
    private static final Duration RESET_CODE_RESEND_DELAY = Duration.ofSeconds(60);
    private static final Duration RESET_GRANT_TTL = Duration.ofMinutes(10);
    private static final int MAX_RESET_CODE_ATTEMPTS = 5;

    @Autowired
    private SubscriberRepository subscriberRepository;

    @Autowired
    private SubscriberService subscriberService;

    @Autowired
    private RateAlertRepository rateAlertRepository;

    @Autowired
    private AlertNotificationRepository alertNotificationRepository;

    @Autowired
    private JavaMailSender mailSender;

    @Value("${spring.mail.host:}")
    private String mailHost;

    @Value("${app.mail.from:}")
    private String mailFrom;

    public java.util.Map<String, Object> register(Subscriber subscriber, String password) {
        java.util.Map<String, Object> result = new java.util.LinkedHashMap<>();
        String email = subscriber.getEmail();
        if (email == null || !email.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")) {
            result.put("error", "Invalid email format");
            return result;
        }
        if (subscriberRepository.findByEmailIgnoreCase(email.trim()).isPresent()) {
            result.put("error", "Email address is already registered");
            return result;
        }
        if (password == null || password.length() < 8) {
            result.put("error", "Password must be at least 8 characters");
            return result;
        }
        if (subscriber.getFirstName() == null || subscriber.getFirstName().isBlank()) {
            result.put("error", "Name is required");
            return result;
        }
        subscriber.setEmail(email.trim());
        subscriber.setNotificationEmail(subscriber.getEmail());
        subscriber.setPasswordHash(passwordEncoder.encode(password));
        subscriber.setRole("USER");
        Subscriber saved = subscriberService.saveSubscriber(subscriber);
        result.put("subscriber", saved);
        return result;
    }

    public java.util.Map<String, Object> login(String email, String password) {
        java.util.Map<String, Object> result = new java.util.LinkedHashMap<>();
        Optional<Subscriber> found = email == null
                ? Optional.empty()
                : subscriberRepository.findByEmailIgnoreCase(email.trim());
        if (found.isEmpty() || !passwordEncoder.matches(password == null ? "" : password,
                found.get().getPasswordHash())) {
            result.put("error", "Invalid email or password");
            return result;
        }
        String token = UUID.randomUUID().toString();
        sessions.put(token, found.get().getId());
        result.put("token", token);
        result.put("subscriber", found.get());
        return result;
    }

    public Optional<Subscriber> getSession(String authorization) {
        if (authorization == null || !authorization.startsWith("Bearer ")) {
            return Optional.empty();
        }
        UUID id = sessions.get(authorization.substring(7));
        return id == null ? Optional.empty() : subscriberRepository.findById(id);
    }

    public void logout(String authorization) {
        if (authorization != null && authorization.startsWith("Bearer ")) {
            sessions.remove(authorization.substring(7));
        }
    }

    public boolean deleteAccount(String authorization) {
        Optional<Subscriber> subscriber = getSession(authorization);
        if (subscriber.isEmpty()) {
            return false;
        }
        UUID subscriberId = subscriber.get().getId();
        String subscriberCode = subscriber.get().getSubscriberCode();
        for (com.example.exchangerate.entity.RateAlert alert : rateAlertRepository.findAll()) {
            if (alert.getSubscriber() != null && alert.getSubscriber().getId().equals(subscriberId)) {
                alertNotificationRepository.findAll().stream()
                        .filter(notification -> notification.getRateAlert() != null
                                && notification.getRateAlert().getId().equals(alert.getId()))
                        .forEach(notification -> alertNotificationRepository.delete(notification));
                rateAlertRepository.delete(alert);
            }
        }
        subscriberRepository.deleteById(subscriberId);
        logout(authorization);
        return true;
    }

    public Subscriber updateProfile(Subscriber subscriber, Map<String, Object> changes) {
        if (changes.containsKey("name")) {
            String name = changes.get("name") instanceof String value ? value : null;
            if (name != null) {
                subscriber.setFirstName(name);
            }
        }
        if (changes.containsKey("notificationEmail")) {
            String notificationEmail = changes.get("notificationEmail") instanceof String value ? value : null;
            subscriber.setNotificationEmail(notificationEmail);
        }
        if (changes.containsKey("phoneNumber")) {
            String phoneNumber = changes.get("phoneNumber") instanceof String value ? value : null;
            subscriber.setPhoneNumber(phoneNumber);
        }
        return subscriberRepository.save(subscriber);
    }

    public void requestPasswordReset(String email) {
        String normalizedEmail = normalizeEmail(email);
        if (normalizedEmail == null) {
            return;
        }

        if (!StringUtils.hasText(mailHost) || !StringUtils.hasText(mailFrom)) {
            throw new IllegalStateException("Password reset email is not configured. Set MAIL_HOST and MAIL_FROM.");
        }

        Optional<Subscriber> subscriber = subscriberRepository.findByEmailIgnoreCase(normalizedEmail);
        if (subscriber.isEmpty()) {
            return;
        }

        Instant now = Instant.now();
        PasswordResetChallenge current = passwordResetChallenges.get(normalizedEmail);
        if (current != null && current.sentAt.plus(RESET_CODE_RESEND_DELAY).isAfter(now)) {
            return;
        }

        String code = String.format("%06d", secureRandom.nextInt(1_000_000));
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(mailFrom);
        message.setTo(normalizedEmail);
        message.setSubject("Exchange Tracker password reset code");
        message.setText("Your password reset code is " + code
                + ". It expires in 10 minutes. If you did not request this, you can ignore this email.");

        try {
            mailSender.send(message);
        } catch (MailException exception) {
            throw new IllegalStateException("Unable to send password reset email.", exception);
        }

        passwordResetChallenges.put(normalizedEmail, new PasswordResetChallenge(
                passwordEncoder.encode(code), now.plus(RESET_CODE_TTL), now));
    }

    public String verifyPasswordResetCode(String email, String code) {
        String normalizedEmail = normalizeEmail(email);
        PasswordResetChallenge challenge = normalizedEmail == null
                ? null
                : passwordResetChallenges.get(normalizedEmail);
        if (challenge == null || !StringUtils.hasText(code)) {
            throw new IllegalArgumentException("Invalid or expired reset code.");
        }

        synchronized (challenge) {
            if (challenge.expiresAt.isBefore(Instant.now())
                    || challenge.failedAttempts >= MAX_RESET_CODE_ATTEMPTS) {
                passwordResetChallenges.remove(normalizedEmail, challenge);
                throw new IllegalArgumentException("Invalid or expired reset code.");
            }
            if (!passwordEncoder.matches(code, challenge.codeHash)) {
                challenge.failedAttempts++;
                if (challenge.failedAttempts >= MAX_RESET_CODE_ATTEMPTS) {
                    passwordResetChallenges.remove(normalizedEmail, challenge);
                }
                throw new IllegalArgumentException("Invalid or expired reset code.");
            }
            passwordResetChallenges.remove(normalizedEmail, challenge);
        }

        String resetToken = UUID.randomUUID().toString();
        passwordResetGrants.put(resetToken,
                new PasswordResetGrant(normalizedEmail, Instant.now().plus(RESET_GRANT_TTL)));
        return resetToken;
    }

    public void resetPassword(String resetToken, String newPassword) {
        if (!StringUtils.hasText(newPassword) || newPassword.length() < 8) {
            throw new IllegalArgumentException("Password must be at least 8 characters.");
        }
        PasswordResetGrant grant = StringUtils.hasText(resetToken)
                ? passwordResetGrants.get(resetToken)
                : null;
        if (grant == null || grant.expiresAt.isBefore(Instant.now())) {
            if (grant != null) {
                passwordResetGrants.remove(resetToken, grant);
            }
            throw new IllegalArgumentException("Invalid or expired password reset session.");
        }

        Subscriber subscriber = subscriberRepository.findByEmailIgnoreCase(grant.email)
                .orElseThrow(() -> new IllegalArgumentException("Invalid or expired password reset session."));
        subscriber.setPasswordHash(passwordEncoder.encode(newPassword));
        subscriberRepository.save(subscriber);
        passwordResetGrants.remove(resetToken, grant);
        sessions.entrySet().removeIf(entry -> entry.getValue().equals(subscriber.getId()));
    }

    private String normalizeEmail(String email) {
        return StringUtils.hasText(email) ? email.trim().toLowerCase(java.util.Locale.ROOT) : null;
    }

    private static final class PasswordResetChallenge {
        private final String codeHash;
        private final Instant expiresAt;
        private final Instant sentAt;
        private int failedAttempts;

        private PasswordResetChallenge(String codeHash, Instant expiresAt, Instant sentAt) {
            this.codeHash = codeHash;
            this.expiresAt = expiresAt;
            this.sentAt = sentAt;
        }
    }

    private static final class PasswordResetGrant {
        private final String email;
        private final Instant expiresAt;

        private PasswordResetGrant(String email, Instant expiresAt) {
            this.email = email;
            this.expiresAt = expiresAt;
        }
    }
}
