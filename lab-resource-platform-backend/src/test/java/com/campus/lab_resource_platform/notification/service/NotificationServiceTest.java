package com.campus.lab_resource_platform.notification.service;

import com.campus.lab_resource_platform.common.exception.ResourceNotFoundException;
import com.campus.lab_resource_platform.notification.dto.NotificationResponse;
import com.campus.lab_resource_platform.notification.entity.Notification;
import com.campus.lab_resource_platform.notification.event.NotificationCreatedEvent;
import com.campus.lab_resource_platform.notification.repository.NotificationRepository;
import com.campus.lab_resource_platform.user.entity.User;
import com.campus.lab_resource_platform.user.repository.UserRepository;
import com.campus.lab_resource_platform.utilization.websocket.UtilizationWebSocketHandler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class NotificationServiceTest {

    @Mock
    private NotificationRepository notificationRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    @Mock
    private UtilizationWebSocketHandler webSocketHandler;

    @InjectMocks
    private NotificationService notificationService;

    private User recipient;

    @BeforeEach
    void setUp() {
        recipient = new User();
        recipient.setId(10L);
        recipient.setEmail("alice@campus.edu");
        recipient.setFullName("Alice Student");
    }

    @Test
    void testCreateNotification_Success() {
        when(userRepository.findById(10L)).thenReturn(Optional.of(recipient));

        Notification saved = new Notification();
        saved.setId(100L);
        saved.setRecipient(recipient);
        saved.setType("BOOKING_CONFIRMED");
        saved.setTitle("Booking Confirmed");
        saved.setMessage("Your booking is confirmed");
        saved.setReferenceType("BOOKING");
        saved.setReferenceId(55L);
        saved.setCreatedAt(Instant.now());

        when(notificationRepository.save(any(Notification.class))).thenReturn(saved);
        when(notificationRepository.countByRecipientAndReadFalse(recipient)).thenReturn(1L);

        NotificationResponse response = notificationService.createNotification(
                10L, "BOOKING_CONFIRMED", "Booking Confirmed",
                "Your booking is confirmed", "BOOKING", 55L);

        assertNotNull(response);
        assertEquals(100L, response.getId());
        assertEquals("BOOKING_CONFIRMED", response.getType());
        assertEquals("Booking Confirmed", response.getTitle());

        verify(eventPublisher).publishEvent(any(NotificationCreatedEvent.class));
        verify(webSocketHandler).broadcastUnreadCount(eq(10L), eq("alice@campus.edu"), eq(1L));
    }

    @Test
    void testGetMyNotifications_WithFilters() {
        when(userRepository.findByEmail("alice@campus.edu")).thenReturn(Optional.of(recipient));

        Notification n = new Notification();
        n.setId(1L);
        n.setRecipient(recipient);
        n.setType("BOOKING_REMINDER");
        n.setTitle("Reminder");
        n.setMessage("Starts soon");
        n.setCreatedAt(Instant.now());

        Page<Notification> page = new PageImpl<>(List.of(n));
        Pageable pageable = PageRequest.of(0, 10);

        when(notificationRepository.findByRecipientAndTypeAndReadFalse(recipient, "BOOKING_REMINDER", pageable))
                .thenReturn(page);

        Page<NotificationResponse> result = notificationService.getMyNotifications(
                "alice@campus.edu", "BOOKING_REMINDER", true, pageable);

        assertNotNull(result);
        assertEquals(1, result.getTotalElements());
        assertEquals("BOOKING_REMINDER", result.getContent().get(0).getType());
    }

    @Test
    void testMarkAsRead_Success() {
        when(userRepository.findByEmail("alice@campus.edu")).thenReturn(Optional.of(recipient));

        Notification n = new Notification();
        n.setId(1L);
        n.setRecipient(recipient);
        n.setRead(false);

        when(notificationRepository.findByIdAndRecipient(1L, recipient)).thenReturn(Optional.of(n));
        when(notificationRepository.countByRecipientAndReadFalse(recipient)).thenReturn(0L);

        notificationService.markAsRead("alice@campus.edu", 1L);

        assertTrue(n.isRead());
        verify(notificationRepository).save(n);
        verify(webSocketHandler).broadcastUnreadCount(eq(10L), eq("alice@campus.edu"), eq(0L));
    }

    @Test
    void testMarkAsRead_NotFound_ThrowsException() {
        when(userRepository.findByEmail("alice@campus.edu")).thenReturn(Optional.of(recipient));
        when(notificationRepository.findByIdAndRecipient(999L, recipient)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () ->
                notificationService.markAsRead("alice@campus.edu", 999L));
    }

    @Test
    void testMarkAllAsRead_Success() {
        when(userRepository.findByEmail("alice@campus.edu")).thenReturn(Optional.of(recipient));
        when(notificationRepository.markAllAsReadByRecipient(recipient)).thenReturn(5);

        int updated = notificationService.markAllAsRead("alice@campus.edu");

        assertEquals(5, updated);
        verify(webSocketHandler).broadcastUnreadCount(eq(10L), eq("alice@campus.edu"), eq(0L));
    }
}
