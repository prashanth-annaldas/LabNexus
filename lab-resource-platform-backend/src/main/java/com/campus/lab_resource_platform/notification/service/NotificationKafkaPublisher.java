
package com.campus.lab_resource_platform.notification.service;

import com.campus.lab_resource_platform.notification.event.NotificationCreatedEvent;

import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.transaction.event.TransactionPhase;

@Component
public class NotificationKafkaPublisher {

    private static final String TOPIC = "lab.notifications";

    private final KafkaTemplate<String, NotificationCreatedEvent> kafkaTemplate;

    public NotificationKafkaPublisher(
            KafkaTemplate<String, NotificationCreatedEvent> kafkaTemplate) {
        this.kafkaTemplate = kafkaTemplate;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void publishNotification(NotificationCreatedEvent event) {
        kafkaTemplate.send(
                TOPIC,
                String.valueOf(event.notificationId()),
                event
        );
    }
}
