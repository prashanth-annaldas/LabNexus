
package com.campus.lab_resource_platform.notification.service;

import com.campus.lab_resource_platform.notification.dto.NotificationPreferenceRequest;
import com.campus.lab_resource_platform.notification.entity.NotificationPreference;
import com.campus.lab_resource_platform.notification.repository.NotificationPreferenceRepository;
import com.campus.lab_resource_platform.user.entity.User;
import com.campus.lab_resource_platform.user.repository.UserRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NotificationPreferenceService {

    private final NotificationPreferenceRepository preferenceRepository;
    private final UserRepository userRepository;

    public NotificationPreferenceService(
            NotificationPreferenceRepository preferenceRepository,
            UserRepository userRepository) {
        this.preferenceRepository = preferenceRepository;
        this.userRepository = userRepository;
    }

    @Transactional
    public NotificationPreference getPreferences(String email) {
        User user = getUser(email);

        return preferenceRepository.findByUser(user)
                .orElseGet(() -> createDefaultPreferences(user));
    }

    @Transactional
    public NotificationPreference updatePreferences(
            String email,
            NotificationPreferenceRequest request) {

        User user = getUser(email);

        if (request.smsEnabled() && (user.getPhone() == null || user.getPhone().trim().isEmpty())) {
            throw new com.campus.lab_resource_platform.common.exception.BadRequestException(
                    "Cannot enable SMS notifications without a registered phone number");
        }

        NotificationPreference preference = preferenceRepository
                .findByUser(user)
                .orElseGet(() -> createDefaultPreferences(user));

        preference.setEmailEnabled(request.emailEnabled());
        preference.setSmsEnabled(request.smsEnabled());
        preference.setPushEnabled(request.pushEnabled());

        return preferenceRepository.save(preference);
    }

    private NotificationPreference createDefaultPreferences(User user) {
        NotificationPreference preference = new NotificationPreference();
        preference.setUser(user);
        return preferenceRepository.save(preference);
    }

    private User getUser(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() ->
                        new IllegalArgumentException("User not found"));
    }
}
