
package com.campus.lab_resource_platform.notification.service;

import com.campus.lab_resource_platform.notification.entity.NotificationChannel;
import com.campus.lab_resource_platform.notification.entity.NotificationDelivery;
import com.campus.lab_resource_platform.notification.entity.NotificationDeliveryStatus;
import com.campus.lab_resource_platform.notification.repository.NotificationDeliveryRepository;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;

@Component
public class NotificationRetryScheduler {

    private static final Logger log =
            LoggerFactory.getLogger(NotificationRetryScheduler.class);

    private final NotificationDeliveryRepository deliveryRepository;
    private final NotificationEmailService emailService;

    public NotificationRetryScheduler(
            NotificationDeliveryRepository deliveryRepository,
            NotificationEmailService emailService) {
        this.deliveryRepository = deliveryRepository;
        this.emailService = emailService;
    }

    @Scheduled(fixedDelay = 300000)
    public void retryFailedDeliveries() {

        List<NotificationDelivery> failedDeliveries =
                deliveryRepository.findByStatusAndNextRetryAtLessThanEqual(
                        NotificationDeliveryStatus.FAILED,
                        Instant.now());

        for (NotificationDelivery delivery : failedDeliveries) {
            try {
                if (delivery.getChannel() != NotificationChannel.EMAIL) {
                    continue;
                }

                if (delivery.getAttemptCount() >= 3) {
                    continue;
                }

                emailService.sendEmail(delivery);

            } catch (Exception exception) {
                log.error(
                        "Failed to retry notification delivery ID {}",
                        delivery.getId(),
                        exception);
            }
        }
    }
}
