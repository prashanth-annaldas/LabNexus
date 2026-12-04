package com.campus.lab_resource_platform.notification.controller;

import com.campus.lab_resource_platform.notification.dto.DeviceTokenRequest;
import com.campus.lab_resource_platform.notification.dto.DeviceTokenResponse;
import com.campus.lab_resource_platform.notification.service.NotificationDeviceTokenService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/notifications/devices")
public class NotificationDeviceTokenController {

    private final NotificationDeviceTokenService deviceTokenService;

    public NotificationDeviceTokenController(NotificationDeviceTokenService deviceTokenService) {
        this.deviceTokenService = deviceTokenService;
    }

    @GetMapping
    public ResponseEntity<List<DeviceTokenResponse>> getMyDeviceTokens(Authentication authentication) {
        return ResponseEntity.ok(deviceTokenService.getMyDeviceTokens(authentication.getName()));
    }

    @PostMapping
    public ResponseEntity<DeviceTokenResponse> registerDeviceToken(
            Authentication authentication,
            @Valid @RequestBody DeviceTokenRequest request) {
        return ResponseEntity.ok(deviceTokenService.registerDeviceToken(authentication.getName(), request));
    }

    @DeleteMapping("/{token}")
    public ResponseEntity<Void> removeDeviceTokenByPath(
            Authentication authentication,
            @PathVariable String token) {
        deviceTokenService.removeDeviceToken(authentication.getName(), token);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping
    public ResponseEntity<Void> removeDeviceTokenByQuery(
            Authentication authentication,
            @RequestParam String token) {
        deviceTokenService.removeDeviceToken(authentication.getName(), token);
        return ResponseEntity.noContent().build();
    }
}
