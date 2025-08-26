package org.example.customerorderservice.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public record UpdateClientRequest(
        @NotBlank String name,
        @NotBlank @Email String email,
        String address
) {}
