
package com.campus.lab_resource_platform.notification.entity;

import com.campus.lab_resource_platform.user.entity.User;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Entity
@Table(
    name = "notification_device_tokens",
    uniqueConstraints = {
        @UniqueConstraint(
            name = "uk_notification_device_token",
            columnNames = "token"
        )
    },
    indexes = {
        @Index(
            name = "idx_device_token_user",
            columnList = "user_id"
        )
    }
)
@Getter
@Setter
@NoArgsConstructor
public class NotificationDeviceToken {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(nullable = false, unique = true, length = 2048)
    private String token;

    @Column(length = 30)
    private String platform;

    @Column(name = "device_name", length = 100)
    private String deviceName;

    @Column(name = "is_active", nullable = false)
    private boolean active = true;

    @Column(name = "last_used_at")
    private Instant lastUsedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) {
            createdAt = Instant.now();
        }

        if (lastUsedAt == null) {
            lastUsedAt = Instant.now();
        }
    }
}
