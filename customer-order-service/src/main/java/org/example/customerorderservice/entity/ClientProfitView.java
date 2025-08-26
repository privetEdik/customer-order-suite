package org.example.customerorderservice.entity;

import jakarta.persistence.*;
import lombok.Getter;
import org.hibernate.annotations.Immutable;
import java.math.BigDecimal;
import java.util.UUID;

@Entity
@Table(name="client_profit")
@Immutable
@Getter
public class ClientProfitView {
    @Id
    @Column(name="client_id")
    private UUID clientId;

    @Column(name="profit", nullable=false)
    private BigDecimal profit;
}
