package org.example.customerorderservice.repositories;


import org.example.customerorderservice.entity.ClientProfitView;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.repository.JpaRepository;
import java.math.BigDecimal;
import java.util.UUID;

public interface ClientProfitViewRepository extends JpaRepository<ClientProfitView, UUID> {
    Page<ClientProfitView> findByProfitBetween(BigDecimal min, BigDecimal max, Pageable pageable);
}
