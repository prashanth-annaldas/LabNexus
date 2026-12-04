
package com.campus.lab_resource_platform.notification.repository;

import com.campus.lab_resource_platform.notification.entity.NotificationPreference;
import com.campus.lab_resource_platform.user.entity.User;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface NotificationPreferenceRepository
        extends JpaRepository<NotificationPreference, Long> {

    Optional<NotificationPreference> findByUser(User user);

    boolean existsByUser(User user);
}
