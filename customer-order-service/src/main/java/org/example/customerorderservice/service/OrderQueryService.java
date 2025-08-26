package org.example.customerorderservice.service;

import lombok.RequiredArgsConstructor;
import org.example.customerorderservice.dto.response.OrderResponse;
import org.example.customerorderservice.entity.Order;
import org.example.customerorderservice.exception.NotFoundException;
import org.example.customerorderservice.repositories.OrderRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@RequiredArgsConstructor
public class OrderQueryService {

    private final OrderRepository orders;

    @Transactional(readOnly = true)
    public OrderResponse get(UUID id) {
        Order order = orders.findById(id).orElseThrow(() -> new NotFoundException("Order not found"));
        return toDto(order);
    }

    @Transactional(readOnly = true)
    public Page<OrderResponse> byClient(UUID clientId, Pageable pageable) {
        return orders.findBySupplierIdOrConsumerId(clientId, clientId, pageable)
                .map(OrderQueryService::toDto);
    }

    private static OrderResponse toDto(Order order) {
        return new OrderResponse(
                order.getId(),
                order.getTitle(),
                order.getSupplier().getId(),
                order.getConsumer().getId(),
                order.getPrice(),
                order.getStatus(),
                order.getStartedAt(),
                order.getFinishedAt(),
                order.getCreatedAt()
        );
    }
}

