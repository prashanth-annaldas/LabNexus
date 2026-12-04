package com.campus.lab_resource_platform.notification.service;

import com.campus.lab_resource_platform.common.exception.BadRequestException;
import com.campus.lab_resource_platform.notification.dto.NotificationPreferenceRequest;
import com.campus.lab_resource_platform.notification.entity.NotificationPreference;
import com.campus.lab_resource_platform.notification.repository.NotificationPreferenceRepository;
import com.campus.lab_resource_platform.user.entity.User;
import com.campus.lab_resource_platform.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class NotificationPreferenceServiceTest {

    @Mock
    private NotificationPreferenceRepository preferenceRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private NotificationPreferenceService preferenceService;

    private User userWithPhone;
    private User userWithoutPhone;

    @BeforeEach
    void setUp() {
        userWithPhone = new User();
        userWithPhone.setId(1L);
        userWithPhone.setEmail("user1@campus.edu");
        userWithPhone.setPhone("+919876543210");

        userWithoutPhone = new User();
        userWithoutPhone.setId(2L);
        userWithoutPhone.setEmail("user2@campus.edu");
        userWithoutPhone.setPhone(null);
    }

    @Test
    void testGetPreferences_DefaultValues() {
        when(userRepository.findByEmail("user1@campus.edu")).thenReturn(Optional.of(userWithPhone));
        when(preferenceRepository.findByUser(userWithPhone)).thenReturn(Optional.empty());

        NotificationPreference createdDefault = new NotificationPreference();
        createdDefault.setUser(userWithPhone);
        when(preferenceRepository.save(any(NotificationPreference.class))).thenReturn(createdDefault);

        NotificationPreference pref = preferenceService.getPreferences("user1@campus.edu");

        assertNotNull(pref);
        assertTrue(pref.isEmailEnabled(), "Default Email preference must be ON");
        assertFalse(pref.isSmsEnabled(), "Default SMS preference must be OFF");
        assertFalse(pref.isPushEnabled(), "Default Push preference must be OFF");
    }

    @Test
    void testUpdatePreferences_Success_WithPhone() {
        when(userRepository.findByEmail("user1@campus.edu")).thenReturn(Optional.of(userWithPhone));

        NotificationPreference existing = new NotificationPreference();
        existing.setUser(userWithPhone);
        when(preferenceRepository.findByUser(userWithPhone)).thenReturn(Optional.of(existing));
        when(preferenceRepository.save(any(NotificationPreference.class))).thenAnswer(inv -> inv.getArgument(0));

        NotificationPreferenceRequest request = new NotificationPreferenceRequest(true, true, true);
        NotificationPreference updated = preferenceService.updatePreferences("user1@campus.edu", request);

        assertTrue(updated.isEmailEnabled());
        assertTrue(updated.isSmsEnabled());
        assertTrue(updated.isPushEnabled());
    }

    @Test
    void testUpdatePreferences_PreventSmsWithoutPhone() {
        when(userRepository.findByEmail("user2@campus.edu")).thenReturn(Optional.of(userWithoutPhone));

        NotificationPreferenceRequest request = new NotificationPreferenceRequest(true, true, false);

        BadRequestException ex = assertThrows(BadRequestException.class, () ->
                preferenceService.updatePreferences("user2@campus.edu", request));

        assertTrue(ex.getMessage().contains("Cannot enable SMS notifications without a registered phone number"));
        verify(preferenceRepository, never()).save(any());
    }
}
