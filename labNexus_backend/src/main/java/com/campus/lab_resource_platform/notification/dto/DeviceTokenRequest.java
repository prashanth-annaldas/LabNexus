package com.campus.lab_resource_platform.notification.dto;

import jakarta.validation.constraints.NotBlank;

public record DeviceTokenRequest(
        @NotBlank(message = "Device token is required")
        String token,
        String platform,
        String deviceName
) {}
