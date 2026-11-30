package com.campus.lab_resource_platform.notification.service;

import com.campus.lab_resource_platform.common.exception.BadRequestException;
import com.campus.lab_resource_platform.common.exception.ResourceNotFoundException;
import com.campus.lab_resource_platform.notification.dto.DeviceTokenRequest;
import com.campus.lab_resource_platform.notification.dto.DeviceTokenResponse;
import com.campus.lab_resource_platform.notification.entity.NotificationDeviceToken;
import com.campus.lab_resource_platform.notification.repository.NotificationDeviceTokenRepository;
import com.campus.lab_resource_platform.user.entity.User;
import com.campus.lab_resource_platform.user.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Service
public class NotificationDeviceTokenService {

    private final NotificationDeviceTokenRepository deviceTokenRepository;
    private final UserRepository userRepository;

    public NotificationDeviceTokenService(
            NotificationDeviceTokenRepository deviceTokenRepository,
            UserRepository userRepository) {
        this.deviceTokenRepository = deviceTokenRepository;
        this.userRepository = userRepository;
    }

    @Transactional
    public DeviceTokenResponse registerDeviceToken(String email, DeviceTokenRequest request) {
        if (request.token() == null || request.token().trim().isEmpty()) {
            throw new BadRequestException("Device token must not be empty");
        }

        User user = getUserByEmail(email);
        String tokenStr = request.token().trim();

        Optional<NotificationDeviceToken> existingOpt = deviceTokenRepository.findByToken(tokenStr);

        NotificationDeviceToken tokenEntity;
        if (existingOpt.isPresent()) {
            tokenEntity = existingOpt.get();
            // Re-assign or update token
            tokenEntity.setUser(user);
            tokenEntity.setActive(true);
            tokenEntity.setLastUsedAt(Instant.now());
            if (request.platform() != null) {
                tokenEntity.setPlatform(request.platform());
            }
            if (request.deviceName() != null) {
                tokenEntity.setDeviceName(request.deviceName());
            }
        } else {
            tokenEntity = new NotificationDeviceToken();
            tokenEntity.setUser(user);
            tokenEntity.setToken(tokenStr);
            tokenEntity.setPlatform(request.platform() != null ? request.platform() : "WEB");
            tokenEntity.setDeviceName(request.deviceName());
            tokenEntity.setActive(true);
            tokenEntity.setLastUsedAt(Instant.now());
        }

        NotificationDeviceToken saved = deviceTokenRepository.save(tokenEntity);
        return DeviceTokenResponse.fromEntity(saved);
    }

    @Transactional(readOnly = true)
    public List<DeviceTokenResponse> getMyDeviceTokens(String email) {
        User user = getUserByEmail(email);
        return deviceTokenRepository.findByUserAndActiveTrue(user).stream()
                .map(DeviceTokenResponse::fromEntity)
                .toList();
    }

    @Transactional
    public void removeDeviceToken(String email, String token) {
        if (token == null || token.trim().isEmpty()) {
            throw new BadRequestException("Device token must not be empty");
        }

        User user = getUserByEmail(email);
        NotificationDeviceToken deviceToken = deviceTokenRepository.findByTokenAndUser(token.trim(), user)
                .orElseThrow(() -> new ResourceNotFoundException("Device token not found for current user"));

        deviceToken.setActive(false);
        deviceTokenRepository.save(deviceToken);
    }

    private User getUserByEmail(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + email));
    }
}
