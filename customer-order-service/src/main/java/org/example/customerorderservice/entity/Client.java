package org.example.customerorderservice.entity;

import jakarta.persistence.*;
import lombok.*;


import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;

@Entity
@Table(name = "clients")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Client {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable=false)
    private String name;

    @Column(nullable=false, unique=true)
    private String email;

    private String address;

    @Column(nullable=false)
    private boolean active = true;

    private OffsetDateTime deactivatedAt;

    @Builder.Default
    @Column(nullable=false, updatable=false)
    private OffsetDateTime createdAt = OffsetDateTime.now(ZoneOffset.UTC);
}

