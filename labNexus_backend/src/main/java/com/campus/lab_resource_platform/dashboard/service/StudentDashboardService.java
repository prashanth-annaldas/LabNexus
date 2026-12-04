package com.campus.lab_resource_platform.dashboard.service;

import com.campus.lab_resource_platform.booking.entity.Booking;
import com.campus.lab_resource_platform.booking.entity.BookingStatus;
import com.campus.lab_resource_platform.booking.repository.BookingRepository;
import com.campus.lab_resource_platform.dashboard.dto.StudentDashboardResponse;
import com.campus.lab_resource_platform.department.entity.Department;
import com.campus.lab_resource_platform.department.repository.DepartmentRepository;
import com.campus.lab_resource_platform.equipment.entity.Equipment;
import com.campus.lab_resource_platform.equipment.entity.EquipmentStatus;
import com.campus.lab_resource_platform.equipment.repository.EquipmentRepository;
import com.campus.lab_resource_platform.user.entity.User;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class StudentDashboardService {

    private static final ZoneId PLATFORM_ZONE = ZoneId.of("Asia/Kolkata");
    private static final DateTimeFormatter MONTH_FORMATTER = DateTimeFormatter.ofPattern("MMM yyyy");

    private final BookingRepository bookingRepository;
    private final EquipmentRepository equipmentRepository;
    private final DepartmentRepository departmentRepository;
    private final EquipmentRecommendationService recommendationService;

    public StudentDashboardService(
            BookingRepository bookingRepository,
            EquipmentRepository equipmentRepository,
            DepartmentRepository departmentRepository,
            EquipmentRecommendationService recommendationService) {
        this.bookingRepository = bookingRepository;
        this.equipmentRepository = equipmentRepository;
        this.departmentRepository = departmentRepository;
        this.recommendationService = recommendationService;
    }

    @Transactional(readOnly = true)
    public StudentDashboardResponse getStudentDashboard(User user) {
        Long userId = user.getId();
        Instant now = Instant.now();

        // 1. Fetch user bookings
        List<Booking> allUserBookings = bookingRepository.findByUserId(userId, Pageable.unpaged()).getContent();

        // 2. Map department names for quick lookup
        Map<Long, String> departmentNames = departmentRepository.findAll().stream()
                .collect(Collectors.toMap(Department::getId, Department::getName, (a, b) -> a));

        String userDeptName = user.getDepartmentId() != null
                ? departmentNames.getOrDefault(user.getDepartmentId(), "Department")
                : "General";

        // 3. Calculate status counts
        long totalBookings = allUserBookings.size();
        long upcoming = 0;
        long completed = 0;
        long cancelled = 0;
        long pending = 0;
        long inUse = 0;
        long rejected = 0;
        long noShow = 0;
        double totalHours = 0.0;
        BigDecimal totalExpenditure = BigDecimal.ZERO;

        for (Booking b : allUserBookings) {
            BookingStatus st = b.getStatus();
            if (st == BookingStatus.CONFIRMED && b.getStartTime() != null && b.getStartTime().isAfter(now)) {
                upcoming++;
            } else if (st == BookingStatus.PENDING_APPROVAL) {
                pending++;
            } else if (st == BookingStatus.IN_USE) {
                inUse++;
            } else if (st == BookingStatus.COMPLETED) {
                completed++;
            } else if (st == BookingStatus.CANCELLED) {
                cancelled++;
            } else if (st == BookingStatus.REJECTED) {
                rejected++;
            } else if (st == BookingStatus.NO_SHOW) {
                noShow++;
            }

            if (st == BookingStatus.COMPLETED || st == BookingStatus.IN_USE) {
                if (b.getStartTime() != null && b.getEndTime() != null) {
                    long durationMins = Duration.between(b.getStartTime(), b.getEndTime()).toMinutes();
                    totalHours += Math.max(0, durationMins) / 60.0;
                }
            }

            BigDecimal fee = b.getActualFee() != null ? b.getActualFee() : b.getEstimatedFee();
            if (fee != null && (st == BookingStatus.COMPLETED || st == BookingStatus.IN_USE || st == BookingStatus.CONFIRMED)) {
                totalExpenditure = totalExpenditure.add(fee);
            }
        }

        // 4. Recent bookings list
        List<StudentDashboardResponse.BookingHistoryItemDto> recentBookings = allUserBookings.stream()
                .sorted(Comparator.comparing(Booking::getStartTime, Comparator.nullsLast(Comparator.reverseOrder())))
                .limit(10)
                .map(b -> {
                    double hrs = 0.0;
                    if (b.getStartTime() != null && b.getEndTime() != null) {
                        hrs = Math.max(0, Duration.between(b.getStartTime(), b.getEndTime()).toMinutes()) / 60.0;
                    }
                    return StudentDashboardResponse.BookingHistoryItemDto.builder()
                            .bookingId(b.getId())
                            .equipmentId(b.getEquipment() != null ? b.getEquipment().getId() : null)
                            .equipmentName(b.getEquipment() != null ? b.getEquipment().getName() : "Unknown")
                            .category(b.getEquipment() != null ? resolveCategory(b.getEquipment()) : "")
                            .startTime(b.getStartTime())
                            .endTime(b.getEndTime())
                            .durationHours(Math.round(hrs * 10.0) / 10.0)
                            .status(b.getStatus() != null ? b.getStatus().name() : "PENDING")
                            .purpose(b.getPurpose())
                            .fee(b.getActualFee() != null ? b.getActualFee() : b.getEstimatedFee())
                            .createdAt(b.getCreatedAt())
                            .build();
                })
                .collect(Collectors.toList());

        // 5. Recently used equipment (unique by equipment ID, ordered by latest booking)
        Map<Long, Booking> latestBookingByEquipment = new LinkedHashMap<>();
        allUserBookings.stream()
                .filter(b -> b.getEquipment() != null)
                .sorted(Comparator.comparing(Booking::getStartTime, Comparator.nullsLast(Comparator.reverseOrder())))
                .forEach(b -> latestBookingByEquipment.putIfAbsent(b.getEquipment().getId(), b));

        List<StudentDashboardResponse.EquipmentUsageStatDto> recentlyUsed = latestBookingByEquipment.values().stream()
                .limit(6)
                .map(b -> {
                    Equipment eq = b.getEquipment();
                    long count = allUserBookings.stream()
                            .filter(x -> x.getEquipment() != null && x.getEquipment().getId().equals(eq.getId()))
                            .count();
                    double hrs = allUserBookings.stream()
                            .filter(x -> x.getEquipment() != null && x.getEquipment().getId().equals(eq.getId()))
                            .mapToDouble(x -> {
                                if (x.getStartTime() != null && x.getEndTime() != null) {
                                    return Duration.between(x.getStartTime(), x.getEndTime()).toMinutes() / 60.0;
                                }
                                return 0.0;
                            }).sum();
                    return StudentDashboardResponse.EquipmentUsageStatDto.builder()
                            .equipmentId(eq.getId())
                            .equipmentName(eq.getName())
                            .assetTag(eq.getAssetTag())
                            .category(resolveCategory(eq))
                            .departmentName(departmentNames.getOrDefault(eq.getDepartmentId(), "Lab"))
                            .status(eq.getStatus() != null ? eq.getStatus().name() : "AVAILABLE")
                            .bookingCount(count)
                            .totalHours(Math.round(hrs * 10.0) / 10.0)
                            .lastUsedAt(b.getStartTime())
                            .build();
                })
                .collect(Collectors.toList());

        // 6. Most frequently booked equipment
        Map<Long, List<Booking>> groupedByEquipment = allUserBookings.stream()
                .filter(b -> b.getEquipment() != null)
                .collect(Collectors.groupingBy(b -> b.getEquipment().getId()));

        List<StudentDashboardResponse.EquipmentUsageStatDto> mostFrequent = groupedByEquipment.entrySet().stream()
                .sorted((e1, e2) -> Integer.compare(e2.getValue().size(), e1.getValue().size()))
                .limit(6)
                .map(entry -> {
                    Booking sample = entry.getValue().get(0);
                    Equipment eq = sample.getEquipment();
                    double hrs = entry.getValue().stream()
                            .mapToDouble(x -> {
                                if (x.getStartTime() != null && x.getEndTime() != null) {
                                    return Duration.between(x.getStartTime(), x.getEndTime()).toMinutes() / 60.0;
                                }
                                return 0.0;
                            }).sum();
                    Instant latest = entry.getValue().stream()
                            .map(Booking::getStartTime)
                            .filter(Objects::nonNull)
                            .max(Instant::compareTo)
                            .orElse(null);

                    return StudentDashboardResponse.EquipmentUsageStatDto.builder()
                            .equipmentId(eq.getId())
                            .equipmentName(eq.getName())
                            .assetTag(eq.getAssetTag())
                            .category(resolveCategory(eq))
                            .departmentName(departmentNames.getOrDefault(eq.getDepartmentId(), "Lab"))
                            .status(eq.getStatus() != null ? eq.getStatus().name() : "AVAILABLE")
                            .bookingCount(entry.getValue().size())
                            .totalHours(Math.round(hrs * 10.0) / 10.0)
                            .lastUsedAt(latest)
                            .build();
                })
                .collect(Collectors.toList());

        // 7. Booking activity over time (grouped by month for the last 6 months)
        Map<YearMonth, List<Booking>> bookingsByMonth = allUserBookings.stream()
                .filter(b -> b.getStartTime() != null)
                .collect(Collectors.groupingBy(b -> YearMonth.from(b.getStartTime().atZone(PLATFORM_ZONE))));

        YearMonth currentYm = YearMonth.now(PLATFORM_ZONE);
        List<StudentDashboardResponse.ActivityTimelineDto> activityOverTime = new ArrayList<>();
        for (int i = 5; i >= 0; i--) {
            YearMonth targetYm = currentYm.minusMonths(i);
            List<Booking> monthBookings = bookingsByMonth.getOrDefault(targetYm, Collections.emptyList());
            double monthHours = monthBookings.stream()
                    .mapToDouble(b -> {
                        if (b.getStartTime() != null && b.getEndTime() != null) {
                            return Duration.between(b.getStartTime(), b.getEndTime()).toMinutes() / 60.0;
                        }
                        return 0.0;
                    }).sum();

            activityOverTime.add(StudentDashboardResponse.ActivityTimelineDto.builder()
                    .period(targetYm.format(MONTH_FORMATTER))
                    .bookingCount(monthBookings.size())
                    .totalHours(Math.round(monthHours * 10.0) / 10.0)
                    .build());
        }

        // 8. Equipment availability for user's department / frequent equipment
        Set<Long> keyEquipmentIds = new LinkedHashSet<>();
        recentlyUsed.forEach(e -> keyEquipmentIds.add(e.getEquipmentId()));
        Long userCollegeId = user.getCollegeId() != null ? user.getCollegeId() : user.getInstitutionId();
        if (userCollegeId != null) {
            List<Equipment> deptEquipments = equipmentRepository.findByInstitutionIdOrCollegeId(userCollegeId, userCollegeId);
            deptEquipments.stream()
                    .filter(e -> user.getDepartmentId() != null && user.getDepartmentId().equals(e.getDepartmentId()))
                    .limit(6)
                    .forEach(e -> keyEquipmentIds.add(e.getId()));
        }

        List<StudentDashboardResponse.EquipmentAvailabilityDto> availabilityList = new ArrayList<>();
        for (Long eqId : keyEquipmentIds) {
            Equipment eq = equipmentRepository.findById(eqId).orElse(null);
            if (eq != null && eq.getStatus() != EquipmentStatus.DECOMMISSIONED) {
                boolean isAvailNow = eq.getStatus() == EquipmentStatus.AVAILABLE;
                availabilityList.add(StudentDashboardResponse.EquipmentAvailabilityDto.builder()
                        .equipmentId(eq.getId())
                        .equipmentName(eq.getName())
                        .category(resolveCategory(eq))
                        .status(eq.getStatus().name())
                        .isAvailableNow(isAvailNow)
                        .nextAvailableSlot(isAvailNow ? now.plus(Duration.ofHours(1)) : null)
                        .build());
            }
        }

        // 9. Recommendations
        var recommendations = recommendationService.getRecommendationsForUser(user, 5);

        return StudentDashboardResponse.builder()
                .userId(userId)
                .userName(user.getFullName())
                .userEmail(user.getEmail())
                .departmentId(user.getDepartmentId())
                .departmentName(userDeptName)
                .totalBookings(totalBookings)
                .upcomingBookings(upcoming)
                .completedBookings(completed)
                .cancelledBookings(cancelled)
                .pendingBookings(pending)
                .inUseBookings(inUse)
                .rejectedBookings(rejected)
                .noShowBookings(noShow)
                .totalHoursUsed(Math.round(totalHours * 10.0) / 10.0)
                .totalExpenditure(totalExpenditure)
                .recentBookings(recentBookings)
                .recentlyUsedEquipment(recentlyUsed)
                .mostFrequentEquipment(mostFrequent)
                .bookingActivityOverTime(activityOverTime)
                .equipmentAvailability(availabilityList)
                .recommendations(recommendations)
                .build();
    }

    private String resolveCategory(Equipment eq) {
        if (eq.getCategory() != null && eq.getCategory().getName() != null) {
            return eq.getCategory().getName();
        }
        if (eq.getLegacyCategory() != null && !eq.getLegacyCategory().isBlank()) {
            return eq.getLegacyCategory();
        }
        return "General";
    }
}
