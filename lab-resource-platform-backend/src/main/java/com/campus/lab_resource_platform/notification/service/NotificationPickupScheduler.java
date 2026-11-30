
package com.campus.lab_resource_platform.notification.service;

import com.campus.lab_resource_platform.notification.entity.Notification;
import com.campus.lab_resource_platform.notification.repository.NotificationRepository;
import com.campus.lab_resource_platform.notification.event.NotificationCreatedEvent;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;

@Component
public class NotificationPickupScheduler {

    private static final Logger log =
            LoggerFactory.getLogger(NotificationPickupScheduler.class);

    private static final String TOPIC = "lab.notifications";

    private final NotificationRepository notificationRepository;
    private final KafkaTemplate<String, NotificationCreatedEvent> kafkaTemplate;

    public NotificationPickupScheduler(
            NotificationRepository notificationRepository,
            KafkaTemplate<String, NotificationCreatedEvent> kafkaTemplate) {
        this.notificationRepository = notificationRepository;
        this.kafkaTemplate = kafkaTemplate;
    }

    @Scheduled(fixedDelay = 60000)
    public void pickupUndeliveredNotifications() {

        Instant cutoff = Instant.now().minusSeconds(120);

        List<Notification> notifications =
                notificationRepository
                        .findNotificationsWithoutDeliveriesBefore(cutoff);

        for (Notification notification : notifications) {
            try {
                NotificationCreatedEvent event =
                        new NotificationCreatedEvent(notification.getId());

                kafkaTemplate.send(
                        TOPIC,
                        notification.getId().toString(),
                        event);

                log.info(
                        "Republished notification ID {} to Kafka",
                        notification.getId());

            } catch (Exception exception) {
                log.error(
                        "Could not republish notification ID {}",
                        notification.getId(),
                        exception);
            }
        }
    }
}
