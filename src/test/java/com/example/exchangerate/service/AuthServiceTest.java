package com.example.exchangerate.service;

import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;
import org.junit.jupiter.api.extension.ExtendWith;

import com.example.exchangerate.entity.Subscriber;
import com.example.exchangerate.repository.AlertNotificationRepository;
import com.example.exchangerate.repository.RateAlertRepository;
import com.example.exchangerate.repository.SubscriberRepository;

import static org.mockito.ArgumentCaptor.forClass;

import org.mockito.ArgumentCaptor;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.Mock;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {
    @Mock
    private SubscriberRepository subscriberRepository;

    @Mock
    private RateAlertRepository rateAlertRepository;

    @Mock
    private AlertNotificationRepository alertNotificationRepository;

    @Mock
    private JavaMailSender mailSender;

    private AuthService authService;
    private SubscriberService subscriberService;
    private Subscriber subscriber;

    @BeforeEach
    void setUp() {
        authService = new AuthService();
        subscriberService = new SubscriberService();
        ReflectionTestUtils.setField(subscriberService, "subscriberRepository", subscriberRepository);
        ReflectionTestUtils.setField(subscriberService, "rateAlertRepository", rateAlertRepository);
        ReflectionTestUtils.setField(authService, "subscriberRepository", subscriberRepository);
        ReflectionTestUtils.setField(authService, "subscriberService", subscriberService);
        ReflectionTestUtils.setField(authService, "rateAlertRepository", rateAlertRepository);
        ReflectionTestUtils.setField(authService, "alertNotificationRepository", alertNotificationRepository);
        ReflectionTestUtils.setField(authService, "mailSender", mailSender);
        ReflectionTestUtils.setField(authService, "mailHost", "smtp.example.com");
        ReflectionTestUtils.setField(authService, "mailFrom", "alerts@example.com");

        subscriber = new Subscriber();
        subscriber.setEmail("person@example.com");
        subscriber.setPasswordHash(new BCryptPasswordEncoder().encode("oldPassword1"));
    }

    @Test
    void assignsUniqueSubscriberCodesWhenRegisteringAccounts() {
        when(subscriberRepository.findByEmailIgnoreCase(any()))
                .thenReturn(Optional.empty());
        when(subscriberRepository.save(any(Subscriber.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Subscriber first = new Subscriber();
        first.setFirstName("First");
        first.setEmail("first@example.com");
        Subscriber second = new Subscriber();
        second.setFirstName("Second");
        second.setEmail("second@example.com");

        authService.register(first, "password123");
        authService.register(second, "password123");

        assertTrue(first.getSubscriberCode().matches("SUB-[A-F0-9]{32}"));
        assertTrue(second.getSubscriberCode().matches("SUB-[A-F0-9]{32}"));
        assertNotEquals(first.getSubscriberCode(), second.getSubscriberCode());
    }

    @Test
    void backfillsSubscriberCodesForExistingAccounts() {
        Subscriber legacy = new Subscriber();
        legacy.setEmail("legacy@example.com");
        when(subscriberRepository.findAll()).thenReturn(List.of(legacy));
        when(subscriberRepository.save(any(Subscriber.class))).thenAnswer(invocation -> invocation.getArgument(0));

        subscriberService.backfillMissingSubscriberCodes();

        assertTrue(legacy.getSubscriberCode().matches("SUB-[A-F0-9]{32}"));
        verify(subscriberRepository).save(legacy);
    }

    @Test
    void verifiesOtpAndChangesPassword() {
        when(subscriberRepository.findByEmailIgnoreCase("person@example.com"))
                .thenReturn(Optional.of(subscriber));
        when(subscriberRepository.save(any(Subscriber.class))).thenAnswer(invocation -> invocation.getArgument(0));

        authService.requestPasswordReset(" PERSON@example.com ");

        ArgumentCaptor<SimpleMailMessage> messageCaptor = forClass(SimpleMailMessage.class);
        verify(mailSender).send(messageCaptor.capture());
        Matcher matcher = Pattern.compile("\\b(\\d{6})\\b").matcher(messageCaptor.getValue().getText());
        assertTrue(matcher.find());

        String resetToken = authService.verifyPasswordResetCode("person@example.com", matcher.group(1));
        authService.resetPassword(resetToken, "newPassword1");

        assertNotEquals("oldPassword1", subscriber.getPasswordHash());
        assertTrue(new BCryptPasswordEncoder().matches("newPassword1", subscriber.getPasswordHash()));
        assertThrows(IllegalArgumentException.class,
                () -> authService.resetPassword(resetToken, "anotherPassword"));
    }

    @Test
    void doesNotSendResetCodeForUnknownAccount() {
        when(subscriberRepository.findByEmailIgnoreCase("unknown@example.com"))
                .thenReturn(Optional.empty());

        authService.requestPasswordReset("unknown@example.com");

        verify(mailSender, never()).send(any(SimpleMailMessage.class));
        verify(subscriberRepository).findByEmailIgnoreCase("unknown@example.com");
    }
}
