package org.example.customerorderservice.dto.response;

import org.example.customerorderservice.entity.OrderStatus;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

public record OrderResponse(
        UUID id,
        String title,
        UUID supplierId,
        UUID consumerId,
        BigDecimal price,
        OrderStatus status,
        OffsetDateTime startedAt,
        OffsetDateTime finishedAt,
        OffsetDateTime createdAt
) {}

