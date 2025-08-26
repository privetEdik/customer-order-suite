package org.example.customerorderservice.repositories;

import org.example.customerorderservice.entity.Order;
import org.example.customerorderservice.entity.OrderStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.UUID;

public interface OrderRepository extends JpaRepository<Order, UUID> {
    boolean existsByTitleAndSupplierIdAndConsumerId(String title, UUID supplierId, UUID consumerId);

    @Query("""
              select coalesce(sum(o.price), 0)
              from Order o
              where o.consumer.id = :consumerId
                and o.status = :status
            """)
    BigDecimal sumPendingForConsumer(@Param("consumerId") UUID consumerId,
                                     @Param("status") OrderStatus status);

    Page<Order> findBySupplierIdOrConsumerId(UUID supplierId, UUID consumerId, Pageable p);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update Order o
            set o.status = org.example.customerorderservice.entity.OrderStatus.REJECTED,
                o.finishedAt = :now
            where o.status = org.example.customerorderservice.entity.OrderStatus.PENDING
              and (o.consumer.id = :clientId or o.supplier.id = :clientId)
            """)
    int bulkRejectPendingByClient(@Param("clientId") UUID clientId,
                                  @Param("now") java.time.OffsetDateTime now);

}


