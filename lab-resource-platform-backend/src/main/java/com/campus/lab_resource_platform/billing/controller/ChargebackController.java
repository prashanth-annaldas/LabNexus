
package com.campus.lab_resource_platform.billing.controller;

import com.campus.lab_resource_platform.billing.dto.ChargebackRequest;
import com.campus.lab_resource_platform.billing.dto.ChargebackResponse;
import com.campus.lab_resource_platform.billing.service.ChargebackService;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/billing/chargebacks")
public class ChargebackController {

    private final ChargebackService chargebackService;

    public ChargebackController(
            ChargebackService chargebackService) {
        this.chargebackService = chargebackService;
    }

    // Create chargeback
    @PostMapping
    public ResponseEntity<ChargebackResponse> createChargeback(
            @Valid @RequestBody ChargebackRequest request,
            Authentication authentication) {

        ChargebackResponse response =
                ChargebackResponse.fromEntity(
                        chargebackService.createChargeback(
                                request.getUsageChargeId(),
                                request.getReason(),
                                authentication.getName()
                        )
                );

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(response);
    }

    // Get all institutional chargebacks
    @GetMapping
    public ResponseEntity<List<ChargebackResponse>> getChargebacks(
            Authentication authentication) {

        List<ChargebackResponse> responses =
                chargebackService.getChargebacks(
                                authentication.getName()
                        ).stream()
                        .map(ChargebackResponse::fromEntity)
                        .toList();

        return ResponseEntity.ok(responses);
    }

    // Approve chargeback
    @PutMapping("/{id}/approve")
    public ResponseEntity<ChargebackResponse> approveChargeback(
            @PathVariable Long id,
            Authentication authentication) {

        return ResponseEntity.ok(
                ChargebackResponse.fromEntity(
                        chargebackService.approveChargeback(
                                id,
                                authentication.getName()
                        )
                )
        );
    }

    // Reject chargeback
    @PutMapping("/{id}/reject")
    public ResponseEntity<ChargebackResponse> rejectChargeback(
            @PathVariable Long id,
            Authentication authentication) {

        return ResponseEntity.ok(
                ChargebackResponse.fromEntity(
                        chargebackService.rejectChargeback(
                                id,
                                authentication.getName()
                        )
                )
        );
    }
}
