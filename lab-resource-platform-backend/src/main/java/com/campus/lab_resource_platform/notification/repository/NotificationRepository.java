
package com.campus.lab_resource_platform.notification.repository;

import com.campus.lab_resource_platform.notification.entity.Notification;
import com.campus.lab_resource_platform.user.entity.User;
import com.campus.lab_resource_platform.notification.entity.NotificationDelivery;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface NotificationRepository extends JpaRepository<Notification, Long> {

    Page<Notification> findByRecipient(User recipient, Pageable pageable);

    Page<Notification> findByRecipientAndReadFalse(
            User recipient, Pageable pageable);

    Page<Notification> findByRecipientAndType(
            User recipient, String type, Pageable pageable);

    Page<Notification> findByRecipientAndTypeAndReadFalse(
            User recipient, String type, Pageable pageable);

    long countByRecipientAndReadFalse(User recipient);

    Optional<Notification> findByIdAndRecipient(
            Long id, User recipient);

    long countByRecipient(User recipient);

    boolean existsByRecipientAndTypeAndReferenceTypeAndReferenceId(
            User recipient, String type, String referenceType, Long referenceId);

    @Query("""
        SELECT COUNT(n) > 0 FROM Notification n
        WHERE n.recipient = :recipient
          AND n.type = :type
          AND n.referenceType = :referenceType
          AND n.referenceId = :referenceId
          AND n.createdAt >= :afterTime
    """)
    boolean existsRecentNotification(
            @Param("recipient") User recipient,
            @Param("type") String type,
            @Param("referenceType") String referenceType,
            @Param("referenceId") Long referenceId,
            @Param("afterTime") Instant afterTime
    );

    @Modifying
    @Query("""
        UPDATE Notification n
        SET n.read = true
        WHERE n.recipient = :recipient
          AND n.read = false
    """)
    int markAllAsReadByRecipient(
            @Param("recipient") User recipient);

            @Query("""
    SELECT n FROM Notification n
    WHERE n.createdAt < :cutoff
      AND NOT EXISTS (
          SELECT d.id FROM NotificationDelivery d
          WHERE d.notification = n
      )
""")
List<Notification> findNotificationsWithoutDeliveriesBefore(
        @Param("cutoff") Instant cutoff);
}
