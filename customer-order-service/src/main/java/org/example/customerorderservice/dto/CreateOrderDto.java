package org.example.customerorderservice.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.util.UUID;

public record CreateOrderDto(
        @NotBlank String title,
        @NotNull UUID supplierId,
        @NotNull UUID consumerId,
        @NotNull @DecimalMin(value="0.01") BigDecimal price
) {}

