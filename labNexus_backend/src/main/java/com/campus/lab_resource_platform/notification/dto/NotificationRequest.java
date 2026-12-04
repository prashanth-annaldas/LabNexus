
package com.campus.lab_resource_platform.notification.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

@Getter
@Setter
@NoArgsConstructor
public class NotificationRequest {

    @NotNull
    private Long recipientId;

    @NotBlank
    @Size(max = 50)
    private String type;

    @NotBlank
    @Size(max = 200)
    private String title;

    @NotBlank
    @Size(max = 2000)
    private String message;

    @Size(max = 100)
    private String referenceType;

    private Long referenceId;
}
