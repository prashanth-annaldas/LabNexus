
package com.campus.lab_resource_platform.notification.service;

import com.campus.lab_resource_platform.notification.entity.*;
import com.campus.lab_resource_platform.notification.repository.*;
import com.campus.lab_resource_platform.user.entity.User;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NotificationDeliveryService {

    private final NotificationDeliveryRepository deliveryRepository;
    private final NotificationPreferenceRepository preferenceRepository;
    private final NotificationDeviceTokenRepository deviceTokenRepository;

    public NotificationDeliveryService(
            NotificationDeliveryRepository deliveryRepository,
            NotificationPreferenceRepository preferenceRepository,
            NotificationDeviceTokenRepository deviceTokenRepository) {
        this.deliveryRepository = deliveryRepository;
        this.preferenceRepository = preferenceRepository;
        this.deviceTokenRepository = deviceTokenRepository;
    }

    @Transactional
    public void prepareDeliveries(Notification notification) {

        User user = notification.getRecipient();

        NotificationPreference preference = preferenceRepository
                .findByUser(user)
                .orElseGet(() -> {
                    NotificationPreference defaults =
                            new NotificationPreference();
                    defaults.setUser(user);
                    return preferenceRepository.save(defaults);
                });

        boolean hasPhone = user.getPhone() != null
                && !user.getPhone().isBlank();

        boolean hasActiveDevices =
                !deviceTokenRepository.findByUserAndActiveTrue(user).isEmpty();

        createDelivery(
                notification,
                NotificationChannel.EMAIL,
                preference.isEmailEnabled()
                        ? NotificationDeliveryStatus.PENDING
                        : NotificationDeliveryStatus.SKIPPED
        );

        createDelivery(
                notification,
                NotificationChannel.SMS,
                preference.isSmsEnabled() && hasPhone
                        ? NotificationDeliveryStatus.PENDING
                        : NotificationDeliveryStatus.SKIPPED
        );

        createDelivery(
                notification,
                NotificationChannel.WEB_PUSH,
                preference.isPushEnabled() && hasActiveDevices
                        ? NotificationDeliveryStatus.PENDING
                        : NotificationDeliveryStatus.SKIPPED
        );
    }

    private void createDelivery(
            Notification notification,
            NotificationChannel channel,
            NotificationDeliveryStatus status) {

        if (deliveryRepository.existsByNotificationAndChannel(
                notification, channel)) {
            return;
        }

        NotificationDelivery delivery = new NotificationDelivery();
        delivery.setNotification(notification);
        delivery.setChannel(channel);
        delivery.setStatus(status);

        deliveryRepository.save(delivery);
    }
}
