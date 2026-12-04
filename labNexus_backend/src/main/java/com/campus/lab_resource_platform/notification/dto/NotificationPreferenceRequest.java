package com.campus.lab_resource_platform.notification.dto;

public record NotificationPreferenceRequest(
        boolean emailEnabled,
        boolean smsEnabled,
        boolean pushEnabled
) {
}