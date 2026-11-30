package com.campus.lab_resource_platform.notification.service;

import com.campus.lab_resource_platform.booking.entity.Booking;
import com.campus.lab_resource_platform.booking.entity.BookingStatus;
import com.campus.lab_resource_platform.booking.repository.BookingRepository;
import com.campus.lab_resource_platform.equipment.entity.CalibrationRecord;
import com.campus.lab_resource_platform.equipment.repository.CalibrationRecordRepository;
import com.campus.lab_resource_platform.notification.repository.NotificationRepository;
import com.campus.lab_resource_platform.user.entity.User;
import com.campus.lab_resource_platform.user.repository.UserRepository;
import com.campus.lab_resource_platform.utilization.dto.IdleAlertDto;
import com.campus.lab_resource_platform.utilization.service.UtilizationAnalyticsService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Lazy;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.List;

@Component
public class NotificationAlertScheduler {

    private static final Logger log = LoggerFactory.getLogger(NotificationAlertScheduler.class);
    private static final ZoneId IST_ZONE = ZoneId.of("Asia/Kolkata");
    private static final DateTimeFormatter TIME_FORMATTER =
            DateTimeFormatter.ofPattern("hh:mm a, dd MMM yyyy").withZone(IST_ZONE);

    private final BookingRepository bookingRepository;
    private final CalibrationRecordRepository calibrationRecordRepository;
    private final UserRepository userRepository;
    private final NotificationService notificationService;
    private final NotificationRepository notificationRepository;
    private final UtilizationAnalyticsService utilizationAnalyticsService;

    public NotificationAlertScheduler(
            BookingRepository bookingRepository,
            CalibrationRecordRepository calibrationRecordRepository,
            UserRepository userRepository,
            NotificationService notificationService,
            NotificationRepository notificationRepository,
            @Lazy UtilizationAnalyticsService utilizationAnalyticsService) {
        this.bookingRepository = bookingRepository;
        this.calibrationRecordRepository = calibrationRecordRepository;
        this.userRepository = userRepository;
        this.notificationService = notificationService;
        this.notificationRepository = notificationRepository;
        this.utilizationAnalyticsService = utilizationAnalyticsService;
    }

    /**
     * Booking reminder job: Runs every 5 minutes and notifies the booking owner
     * 60 minutes before the booking starts.
     */
    @Scheduled(cron = "0 */5 * * * ?", zone = "Asia/Kolkata")
    @Transactional
    public void remindUpcomingBookings() {
        Instant now = Instant.now();
        Instant windowEnd = now.plus(65, ChronoUnit.MINUTES);

        List<Booking> upcomingBookings;
        try {
            upcomingBookings = bookingRepository.findByStatusAndStartTimeBetween(
                    BookingStatus.CONFIRMED, now, windowEnd);
        } catch (Exception ex) {
            log.error("Error retrieving upcoming bookings for reminder job", ex);
            return;
        }

        for (Booking booking : upcomingBookings) {
            try {
                User owner = booking.getUser();
                if (owner == null) {
                    continue;
                }

                boolean alreadyNotified = notificationRepository
                        .existsByRecipientAndTypeAndReferenceTypeAndReferenceId(
                                owner, "BOOKING_REMINDER", "BOOKING", booking.getId());

                if (alreadyNotified) {
                    continue;
                }

                String equipName = booking.getEquipment() != null ? booking.getEquipment().getName() : "Equipment";
                String formattedStart = TIME_FORMATTER.format(booking.getStartTime());

                String title = "Upcoming Booking Reminder";
                String message = String.format(
                        "Reminder: Your booking for %s starts at %s (in less than 60 minutes).",
                        equipName, formattedStart
                );

                notificationService.createNotification(
                        owner.getId(),
                        "BOOKING_REMINDER",
                        title,
                        message,
                        "BOOKING",
                        booking.getId()
                );
                log.info("Sent booking reminder to user {} for booking ID {}", owner.getEmail(), booking.getId());

            } catch (Exception ex) {
                log.error("Failed to process booking reminder for booking ID {}", booking.getId(), ex);
            }
        }
    }

    /**
     * Calibration expiry job: Runs daily at 6:00 AM and notifies Lab Managers
     * once for each expired calibration record.
     */
    @Scheduled(cron = "0 0 6 * * ?", zone = "Asia/Kolkata")
    @Transactional
    public void checkCalibrationExpiry() {
        LocalDate today = LocalDate.now(IST_ZONE);
        List<CalibrationRecord> expiredRecords;
        try {
            expiredRecords = calibrationRecordRepository.findByNextCalibrationDateBefore(today);
        } catch (Exception ex) {
            log.error("Error retrieving expired calibration records", ex);
            return;
        }

        List<User> labManagers = getLabManagers();
        if (labManagers.isEmpty()) {
            log.debug("No Lab Managers found for calibration expiry alerts");
            return;
        }

        for (CalibrationRecord record : expiredRecords) {
            try {
                String equipName = record.getEquipment() != null ? record.getEquipment().getName() : "Equipment";
                String assetTag = record.getEquipment() != null ? record.getEquipment().getAssetTag() : "";
                String expiryStr = record.getNextCalibrationDate() != null
                        ? record.getNextCalibrationDate().toString()
                        : "past date";

                String title = "Calibration Expired";
                String message = String.format(
                        "Calibration has expired for equipment '%s' (Asset Tag: %s) on %s. Please schedule calibration immediately.",
                        equipName, assetTag, expiryStr
                );

                for (User manager : labManagers) {
                    try {
                        boolean alreadyNotified = notificationRepository
                                .existsByRecipientAndTypeAndReferenceTypeAndReferenceId(
                                        manager, "CALIBRATION_EXPIRED", "CALIBRATION", record.getId());

                        if (!alreadyNotified) {
                            notificationService.createNotification(
                                    manager.getId(),
                                    "CALIBRATION_EXPIRED",
                                    title,
                                    message,
                                    "CALIBRATION",
                                    record.getId()
                            );
                        }
                    } catch (Exception e) {
                        log.error("Failed to notify manager {} for calibration ID {}", manager.getEmail(), record.getId(), e);
                    }
                }

            } catch (Exception ex) {
                log.error("Failed to process calibration record ID {}", record.getId(), ex);
            }
        }
    }

    /**
     * Idle equipment alert job: Runs daily at 6:30 AM and notifies Lab Managers
     * at most once a week for each equipment.
     */
    @Scheduled(cron = "0 30 6 * * ?", zone = "Asia/Kolkata")
    @Transactional
    public void checkIdleEquipment() {
        List<IdleAlertDto> idleAlerts;
        try {
            idleAlerts = utilizationAnalyticsService.getIdleAlerts("ALL", null);
        } catch (Exception ex) {
            log.error("Error retrieving idle equipment alerts", ex);
            return;
        }

        if (idleAlerts == null || idleAlerts.isEmpty()) {
            return;
        }

        List<User> labManagers = getLabManagers();
        if (labManagers.isEmpty()) {
            return;
        }

        Instant oneWeekAgo = Instant.now().minus(7, ChronoUnit.DAYS);

        for (IdleAlertDto alert : idleAlerts) {
            try {
                Long equipId = alert.getEquipmentId();
                String equipName = alert.getEquipmentName();
                String assetTag = alert.getAssetTag() != null ? alert.getAssetTag() : "";
                double idlePct = alert.getIdlePercentage();

                String title = "Idle Equipment Alert";
                String message = String.format(
                        "Equipment '%s' (Asset Tag: %s) has been identified as idle with %.1f%% idle percentage over the past 30 days. Consider enabling sharing or reallocation.",
                        equipName, assetTag, idlePct
                );

                for (User manager : labManagers) {
                    try {
                        boolean notifiedWithinWeek = notificationRepository.existsRecentNotification(
                                manager, "EQUIPMENT_IDLE", "EQUIPMENT", equipId, oneWeekAgo);

                        if (!notifiedWithinWeek) {
                            notificationService.createNotification(
                                    manager.getId(),
                                    "EQUIPMENT_IDLE",
                                    title,
                                    message,
                                    "EQUIPMENT",
                                    equipId
                            );
                        }
                    } catch (Exception e) {
                        log.error("Failed to notify manager {} for idle equipment ID {}", manager.getEmail(), equipId, e);
                    }
                }

            } catch (Exception ex) {
                log.error("Failed to process idle alert for equipment ID {}", alert.getEquipmentId(), ex);
            }
        }
    }

    private List<User> getLabManagers() {
        return userRepository.findAll().stream()
                .filter(u -> u.getRole() == User.Role.LAB_MANAGER)
                .toList();
    }
}
