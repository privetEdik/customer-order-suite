package org.example.customerorderservice.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.example.customerorderservice.entity.Order;
import org.example.customerorderservice.entity.OrderStatus;
import org.example.customerorderservice.exception.NotFoundException;
import org.example.customerorderservice.repositories.ClientRepository;
import org.example.customerorderservice.repositories.OrderRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class OrderProcessor {
    private final OrderRepository orders;
    private final ClientRepository clients;

    @Transactional
    public void finalizeOrder(UUID orderId) {
        Order order = orders.findById(orderId).orElseThrow(() -> new NotFoundException("Order not found"));

        if (order.getStatus() != OrderStatus.PENDING) return;

        boolean supplierActive = clients.isActive(order.getSupplier().getId());
        boolean consumerActive = clients.isActive(order.getConsumer().getId());

        if (!supplierActive || !consumerActive) {
            order.setStatus(OrderStatus.REJECTED);
            order.setFinishedAt(OffsetDateTime.now(ZoneOffset.UTC));
            log.info("Client not active - order {} -> REJECTED", order.getId());
        } else {
            order.setStatus(OrderStatus.PROCESSED);
            order.setFinishedAt(OffsetDateTime.now(ZoneOffset.UTC));
            log.info("order {} -> PROCESSED", order.getId());
        }
    }

}

