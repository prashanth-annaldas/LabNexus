
package com.campus.lab_resource_platform.notification.controller;

import com.campus.lab_resource_platform.notification.dto.NotificationPreferenceRequest;
import com.campus.lab_resource_platform.notification.dto.NotificationPreferenceResponse;
import com.campus.lab_resource_platform.notification.entity.NotificationPreference;
import com.campus.lab_resource_platform.notification.service.NotificationPreferenceService;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/notifications/preferences")
public class NotificationPreferenceController {

    private final NotificationPreferenceService preferenceService;

    public NotificationPreferenceController(
            NotificationPreferenceService preferenceService) {
        this.preferenceService = preferenceService;
    }

    @GetMapping
    public ResponseEntity<NotificationPreferenceResponse> getPreferences(
            Authentication authentication) {

        NotificationPreference preference =
                preferenceService.getPreferences(authentication.getName());

        return ResponseEntity.ok(
                NotificationPreferenceResponse.fromEntity(preference));
    }

    @PutMapping
    public ResponseEntity<NotificationPreferenceResponse> updatePreferences(
            Authentication authentication,
            @RequestBody NotificationPreferenceRequest request) {

        NotificationPreference preference =
                preferenceService.updatePreferences(
                        authentication.getName(), request);

        return ResponseEntity.ok(
                NotificationPreferenceResponse.fromEntity(preference));
    }
}
