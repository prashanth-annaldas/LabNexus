
package com.campus.lab_resource_platform.notification.repository;

import com.campus.lab_resource_platform.notification.entity.Notification;
import com.campus.lab_resource_platform.notification.entity.NotificationDelivery;
import com.campus.lab_resource_platform.notification.entity.NotificationDeliveryStatus;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface NotificationDeliveryRepository
        extends JpaRepository<NotificationDelivery, Long> {

    Optional<NotificationDelivery> findByNotificationAndChannel(
            Notification notification,
            com.campus.lab_resource_platform.notification.entity.NotificationChannel channel);

    List<NotificationDelivery> findByStatusAndNextRetryAtLessThanEqual(
            NotificationDeliveryStatus status,
            Instant currentTime);

    boolean existsByNotificationAndChannel(
            Notification notification,
            com.campus.lab_resource_platform.notification.entity.NotificationChannel channel);

    List<NotificationDelivery> findByNotification(Notification notification);
}
