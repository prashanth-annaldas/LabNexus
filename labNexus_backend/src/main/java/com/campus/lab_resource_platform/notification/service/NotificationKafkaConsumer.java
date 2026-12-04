
package com.campus.lab_resource_platform.notification.service;

import com.campus.lab_resource_platform.notification.entity.Notification;
import com.campus.lab_resource_platform.notification.event.NotificationCreatedEvent;
import com.campus.lab_resource_platform.notification.event.NotificationDeliveryReadyEvent;
import com.campus.lab_resource_platform.notification.repository.NotificationRepository;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class NotificationKafkaConsumer {

    private final NotificationRepository notificationRepository;
    private final NotificationDeliveryService deliveryService;
    private final ApplicationEventPublisher eventPublisher;

    public NotificationKafkaConsumer(
            NotificationRepository notificationRepository,
            NotificationDeliveryService deliveryService,
            ApplicationEventPublisher eventPublisher) {
        this.notificationRepository = notificationRepository;
        this.deliveryService = deliveryService;
        this.eventPublisher = eventPublisher;
    }

    @KafkaListener(
            topics = "lab.notifications",
            groupId = "lab-resource-platform-notifications"
    )
    @Transactional
    public void consume(NotificationCreatedEvent event) {

        Notification notification = notificationRepository
                .findById(event.notificationId())
                .orElseThrow(() ->
                        new IllegalStateException(
                                "Notification not found: "
                                        + event.notificationId()));

        deliveryService.prepareDeliveries(notification);

        eventPublisher.publishEvent(
                new NotificationDeliveryReadyEvent(notification.getId())
        );
    }
}
