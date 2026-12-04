package com.campus.lab_resource_platform.notification.dto;

import com.campus.lab_resource_platform.notification.entity.NotificationPreference;

import java.time.Instant;

public record NotificationPreferenceResponse(
        boolean emailEnabled,
        boolean smsEnabled,
        boolean pushEnabled,
        boolean inAppEnabled,
        Instant updatedAt
) {
    public static NotificationPreferenceResponse fromEntity(
            NotificationPreference preference) {

        return new NotificationPreferenceResponse(
                preference.isEmailEnabled(),
                preference.isSmsEnabled(),
                preference.isPushEnabled(),
                true,
                preference.getUpdatedAt()
        );
    }
}