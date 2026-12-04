
package com.campus.lab_resource_platform.notification.service;

import com.campus.lab_resource_platform.notification.entity.Notification;
import com.campus.lab_resource_platform.notification.event.NotificationDeliveryReadyEvent;
import com.campus.lab_resource_platform.notification.repository.NotificationRepository;

import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.transaction.event.TransactionPhase;

@Component
public class NotificationDeliveryEventListener {

    private final NotificationRepository notificationRepository;
    private final NotificationDeliveryDispatcher deliveryDispatcher;

    public NotificationDeliveryEventListener(
            NotificationRepository notificationRepository,
            NotificationDeliveryDispatcher deliveryDispatcher) {
        this.notificationRepository = notificationRepository;
        this.deliveryDispatcher = deliveryDispatcher;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void handleDeliveryReady(NotificationDeliveryReadyEvent event) {

        Notification notification = notificationRepository
                .findById(event.notificationId())
                .orElseThrow(() ->
                        new IllegalStateException(
                                "Notification not found: "
                                        + event.notificationId()));

        deliveryDispatcher.dispatch(notification);
    }
}
