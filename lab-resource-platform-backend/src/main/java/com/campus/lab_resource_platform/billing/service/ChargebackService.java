
package com.campus.lab_resource_platform.billing.service;

import com.campus.lab_resource_platform.billing.entity.Chargeback;
import com.campus.lab_resource_platform.billing.entity.ChargebackStatus;
import com.campus.lab_resource_platform.billing.entity.UsageCharge;
import com.campus.lab_resource_platform.billing.repository.ChargebackRepository;
import com.campus.lab_resource_platform.billing.repository.UsageChargeRepository;
import com.campus.lab_resource_platform.common.exception.BadRequestException;
import com.campus.lab_resource_platform.common.exception.ForbiddenException;
import com.campus.lab_resource_platform.common.exception.ResourceNotFoundException;
import com.campus.lab_resource_platform.user.entity.User;
import com.campus.lab_resource_platform.user.repository.UserRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class ChargebackService {

    private final ChargebackRepository chargebackRepository;
    private final UsageChargeRepository usageChargeRepository;
    private final UserRepository userRepository;

    public ChargebackService(
            ChargebackRepository chargebackRepository,
            UsageChargeRepository usageChargeRepository,
            UserRepository userRepository) {

        this.chargebackRepository = chargebackRepository;
        this.usageChargeRepository = usageChargeRepository;
        this.userRepository = userRepository;
    }

    // Create a new chargeback
    @Transactional
    public Chargeback createChargeback(
            Long usageChargeId,
            String reason,
            String userEmail) {

        User user = getUser(userEmail);
        validateStaffAccess(user);

        UsageCharge usageCharge = usageChargeRepository.findById(usageChargeId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Usage charge not found: " + usageChargeId));

        Long institutionId = getInstitutionId(user);

        if (!institutionId.equals(usageCharge.getInstitutionId())) {
            throw new ForbiddenException(
                    "You cannot create a chargeback for another institution");
        }

        if (chargebackRepository.existsByUsageChargeId(usageChargeId)) {
            throw new BadRequestException(
                    "A chargeback already exists for this usage charge");
        }

        if (usageCharge.getTotalCharge() == null ||
                usageCharge.getTotalCharge().signum() <= 0) {
            throw new BadRequestException(
                    "Usage charge amount must be greater than zero");
        }

        Chargeback chargeback = Chargeback.builder()
                .usageCharge(usageCharge)
                .institutionId(institutionId)
                .departmentId(usageCharge.getDepartmentId())
                .amount(usageCharge.getTotalCharge())
                .reason(reason)
                .status(ChargebackStatus.PENDING)
                .requestedBy(user)
                .build();

        return chargebackRepository.save(chargeback);
    }

    // Get chargebacks belonging to the logged-in institution
    @Transactional(readOnly = true)
    public List<Chargeback> getChargebacks(String userEmail) {

        User user = getUser(userEmail);
        validateStaffAccess(user);

        return chargebackRepository
                .findByInstitutionIdOrderByCreatedAtDesc(
                        getInstitutionId(user));
    }

    // Approve a pending chargeback
    @Transactional
    public Chargeback approveChargeback(
            Long id,
            String userEmail) {

        User user = getUser(userEmail);
        validateAdmin(user);

        Chargeback chargeback = getChargeback(id);
        validateSameInstitution(chargeback, user);
        validatePending(chargeback);

        chargeback.setStatus(ChargebackStatus.APPROVED);
        chargeback.setReviewedBy(user);

        return chargebackRepository.save(chargeback);
    }

    // Reject a pending chargeback
    @Transactional
    public Chargeback rejectChargeback(
            Long id,
            String userEmail) {

        User user = getUser(userEmail);
        validateAdmin(user);

        Chargeback chargeback = getChargeback(id);
        validateSameInstitution(chargeback, user);
        validatePending(chargeback);

        chargeback.setStatus(ChargebackStatus.REJECTED);
        chargeback.setReviewedBy(user);

        return chargebackRepository.save(chargeback);
    }

    private User getUser(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() ->
                        new ResourceNotFoundException("User not found"));
    }

    private Chargeback getChargeback(Long id) {
        return chargebackRepository.findById(id)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Chargeback not found: " + id));
    }

    private Long getInstitutionId(User user) {
        Long id = user.getInstitutionId() != null
                ? user.getInstitutionId()
                : user.getCollegeId();

        if (id == null) {
            throw new BadRequestException(
                    "User is not associated with an institution");
        }

        return id;
    }

    private void validateStaffAccess(User user) {
        if (user.getRole() != User.Role.INSTITUTION_ADMINISTRATOR
                && user.getRole() != User.Role.LAB_MANAGER) {

            throw new ForbiddenException(
                    "Only Institution Administrators and Lab Managers can access chargebacks");
        }
    }

    private void validateAdmin(User user) {
        if (user.getRole() != User.Role.INSTITUTION_ADMINISTRATOR) {
            throw new ForbiddenException(
                    "Only Institution Administrators can approve or reject chargebacks");
        }
    }

    private void validateSameInstitution(
            Chargeback chargeback,
            User user) {

        if (!chargeback.getInstitutionId()
                .equals(getInstitutionId(user))) {

            throw new ForbiddenException(
                    "You cannot modify another institution's chargeback");
        }
    }

    private void validatePending(Chargeback chargeback) {
        if (chargeback.getStatus() != ChargebackStatus.PENDING) {
            throw new BadRequestException(
                    "Only pending chargebacks can be reviewed");
        }
    }
}
