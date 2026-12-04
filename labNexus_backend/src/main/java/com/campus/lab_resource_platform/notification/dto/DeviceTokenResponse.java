package com.campus.lab_resource_platform.notification.dto;

import com.campus.lab_resource_platform.notification.entity.NotificationDeviceToken;

import java.time.Instant;

public record DeviceTokenResponse(
        Long id,
        Long userId,
        String token,
        String platform,
        String deviceName,
        boolean active,
        Instant lastUsedAt,
        Instant createdAt
) {
    public static DeviceTokenResponse fromEntity(NotificationDeviceToken entity) {
        return new DeviceTokenResponse(
                entity.getId(),
                entity.getUser() != null ? entity.getUser().getId() : null,
                entity.getToken(),
                entity.getPlatform(),
                entity.getDeviceName(),
                entity.isActive(),
                entity.getLastUsedAt(),
                entity.getCreatedAt()
        );
    }
}
