package org.example.customerorderservice.service;

import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.example.customerorderservice.constant.Constant;
import org.example.customerorderservice.dto.CreateOrderDto;
import org.example.customerorderservice.entity.Client;
import org.example.customerorderservice.entity.ClientProfitView;
import org.example.customerorderservice.entity.Order;
import org.example.customerorderservice.entity.OrderStatus;
import org.example.customerorderservice.exception.BadRequestException;
import org.example.customerorderservice.exception.ConflictException;
import org.example.customerorderservice.exception.NotFoundException;
import org.example.customerorderservice.repositories.ClientProfitViewRepository;
import org.example.customerorderservice.repositories.ClientRepository;
import org.example.customerorderservice.repositories.OrderRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Random;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import static org.example.customerorderservice.constant.Constant.PRICE_MORE_THAN;

@Slf4j
@Service
@RequiredArgsConstructor
public class OrderService {
    private final ClientRepository clients;
    private final OrderRepository orders;
    private final ClientProfitViewRepository profits;
    private final OrderProcessor processor;


    private final ExecutorService executor = Executors.newCachedThreadPool();
    private final Random random = new Random();

    @Transactional
    public UUID initiate(CreateOrderDto dto) {
        log.info("Initiating order: {}", dto);
        if (dto.price() == null || dto.price().signum() <= PRICE_MORE_THAN) {
            log.error("Price must be > " + PRICE_MORE_THAN);
            throw new BadRequestException("Price must be > " + PRICE_MORE_THAN);
        }

        if (dto.supplierId().equals(dto.consumerId())) {
            log.error("Supplier and consumer must be different");
            throw new BadRequestException("Supplier and consumer must be different");
        }


        Client supplier = clients.findById(dto.supplierId())
                .orElseThrow(() ->
                {
                    log.error("Supplier not found");
                    return new NotFoundException("Supplier not found");
                });
        Client consumer = clients.findByIdForUpdate(dto.consumerId())
                .orElseThrow(() -> {
                    log.error("Consumer not found");
                    return new NotFoundException("Consumer not found");
                });

        if (!supplier.isActive() || !consumer.isActive()) {
            log.error("Client is inactive");
            throw new ConflictException("Client is inactive");
        }

        if (orders.existsByTitleAndSupplierIdAndConsumerId(dto.title(), supplier.getId(), consumer.getId())) {
            log.error("Order already exists");
            throw new ConflictException("Order with the same business key already exists");
        }

        BigDecimal processed = profits.findById(consumer.getId())
                .map(ClientProfitView::getProfit).orElse(BigDecimal.ZERO);

        BigDecimal pending = orders.sumPendingForConsumer(consumer.getId(), OrderStatus.PENDING);
        BigDecimal prospective = processed.subtract(pending).subtract(dto.price());
        if (prospective.compareTo(BigDecimal.valueOf(Constant.PROFIT_LESS_THAN)) <= 0) {
            log.error("Consumer profit threshold exceeded");
            throw new ConflictException("Consumer profit threshold exceeded");
        }

        Order order = Order.builder()
                .title(dto.title())
                .supplier(supplier)
                .consumer(consumer)
                .price(dto.price())
                .status(OrderStatus.PENDING)
                .startedAt(OffsetDateTime.now(ZoneOffset.UTC))
                .build();

        log.info("Order created  - status PENDING");
        orders.save(order);

        executor.submit(() -> {
            try {
                Thread.sleep(1000 + (long) random.nextInt(9000));
            } catch (InterruptedException ignored) {
                log.error("pause error for load emulation: {}", ignored.getMessage(), ignored);
            }
            processor.finalizeOrder(order.getId());
        });
        return order.getId();
    }

    @PreDestroy
    public void shutdown() {
        executor.shutdown();
    }
}

