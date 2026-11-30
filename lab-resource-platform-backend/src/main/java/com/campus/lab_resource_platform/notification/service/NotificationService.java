
package com.campus.lab_resource_platform.notification.service;

import com.campus.lab_resource_platform.notification.dto.NotificationRequest;
import com.campus.lab_resource_platform.notification.dto.NotificationResponse;
import com.campus.lab_resource_platform.notification.entity.Notification;
import com.campus.lab_resource_platform.notification.event.NotificationCreatedEvent;
import com.campus.lab_resource_platform.notification.repository.NotificationRepository;
import com.campus.lab_resource_platform.user.entity.User;
import com.campus.lab_resource_platform.user.repository.UserRepository;
import com.campus.lab_resource_platform.common.exception.ResourceNotFoundException;

import com.campus.lab_resource_platform.utilization.websocket.UtilizationWebSocketHandler;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Lazy;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NotificationService {

    private final NotificationRepository notificationRepository;
    private final UserRepository userRepository;
    private final ApplicationEventPublisher eventPublisher;
    private final UtilizationWebSocketHandler webSocketHandler;

    public NotificationService(
            NotificationRepository notificationRepository,
            UserRepository userRepository,
            ApplicationEventPublisher eventPublisher,
            @Lazy UtilizationWebSocketHandler webSocketHandler) {
        this.notificationRepository = notificationRepository;
        this.userRepository = userRepository;
        this.eventPublisher = eventPublisher;
        this.webSocketHandler = webSocketHandler;
    }

    @Transactional
    public NotificationResponse createNotification(
            Long recipientId,
            String type,
            String title,
            String message,
            String referenceType,
            Long referenceId) {

        User recipient = userRepository.findById(recipientId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Recipient not found"));

        Notification notification = new Notification();
        notification.setRecipient(recipient);
        notification.setType(type);
        notification.setTitle(title);
        notification.setMessage(message);
        notification.setReferenceType(referenceType);
        notification.setReferenceId(referenceId);

        Notification savedNotification =
                notificationRepository.save(notification);

        eventPublisher.publishEvent(
                new NotificationCreatedEvent(savedNotification.getId())
        );

        pushUnreadCount(recipient);

        return NotificationResponse.fromEntity(savedNotification);
    }

    @Transactional
    public NotificationResponse createNotification(NotificationRequest request) {
        return createNotification(
                request.getRecipientId(),
                request.getType(),
                request.getTitle(),
                request.getMessage(),
                request.getReferenceType(),
                request.getReferenceId()
        );
    }

    @Transactional(readOnly = true)
    public Page<NotificationResponse> getMyNotifications(
            String email,
            String type,
            Boolean unreadOnly,
            Pageable pageable) {

        User recipient = getUserByEmail(email);

        Page<Notification> notifications;

        if (type != null && !type.isBlank()
                && Boolean.TRUE.equals(unreadOnly)) {
            notifications = notificationRepository
                    .findByRecipientAndTypeAndReadFalse(
                            recipient, type, pageable);
        } else if (type != null && !type.isBlank()) {
            notifications = notificationRepository
                    .findByRecipientAndType(recipient, type, pageable);
        } else if (Boolean.TRUE.equals(unreadOnly)) {
            notifications = notificationRepository
                    .findByRecipientAndReadFalse(recipient, pageable);
        } else {
            notifications = notificationRepository
                    .findByRecipient(recipient, pageable);
        }

        return notifications.map(NotificationResponse::fromEntity);
    }

    @Transactional(readOnly = true)
    public long getUnreadCount(String email) {
        User recipient = getUserByEmail(email);
        return notificationRepository.countByRecipientAndReadFalse(recipient);
    }

    @Transactional
    public void markAsRead(String email, Long notificationId) {
        User recipient = getUserByEmail(email);

        Notification notification = notificationRepository
                .findByIdAndRecipient(notificationId, recipient)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Notification not found"));

        notification.setRead(true);
        notificationRepository.save(notification);

        pushUnreadCount(recipient);
    }

    @Transactional
    public int markAllAsRead(String email) {
        User recipient = getUserByEmail(email);

        int updated = notificationRepository
                .markAllAsReadByRecipient(recipient);

        if (webSocketHandler != null) {
            try {
                webSocketHandler.broadcastUnreadCount(recipient.getId(), recipient.getEmail(), 0L);
            } catch (Exception ignored) {}
        }

        return updated;
    }

    private void pushUnreadCount(User recipient) {
        if (webSocketHandler != null && recipient != null) {
            try {
                long count = notificationRepository.countByRecipientAndReadFalse(recipient);
                webSocketHandler.broadcastUnreadCount(recipient.getId(), recipient.getEmail(), count);
            } catch (Exception ignored) {}
        }
    }

    private User getUserByEmail(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() ->
                        new ResourceNotFoundException("User not found"));
    }
}
