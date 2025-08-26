package org.example.customerorderservice.dto.response;

import java.time.OffsetDateTime;
import java.util.UUID;

public record ClientResponse(
        UUID id,
        String name,
        String email,
        String address,
        boolean active,
        OffsetDateTime deactivatedAt,
        OffsetDateTime createdAt
) {
}
