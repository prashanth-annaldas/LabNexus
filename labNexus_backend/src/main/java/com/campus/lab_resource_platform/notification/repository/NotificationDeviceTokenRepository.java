
package com.campus.lab_resource_platform.notification.repository;

import com.campus.lab_resource_platform.notification.entity.NotificationDeviceToken;
import com.campus.lab_resource_platform.user.entity.User;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface NotificationDeviceTokenRepository
        extends JpaRepository<NotificationDeviceToken, Long> {

    List<NotificationDeviceToken> findByUserAndActiveTrue(User user);

    Optional<NotificationDeviceToken> findByToken(String token);

    Optional<NotificationDeviceToken> findByTokenAndUser(
            String token, User user);

    boolean existsByToken(String token);
}
