package org.example.customerorderservice.dto;

import java.math.BigDecimal;
import java.util.UUID;

public record ClientProfit(UUID clientId, BigDecimal profit) {}

