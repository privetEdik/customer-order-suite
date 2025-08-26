package org.example.customerorderservice.controllers;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.example.customerorderservice.constant.Constant;
import org.example.customerorderservice.dto.CreateOrderDto;
import org.example.customerorderservice.dto.response.OrderResponse;
import org.example.customerorderservice.service.OrderQueryService;
import org.example.customerorderservice.service.OrderService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.UUID;

@Tag(name = "Orders", description = "Order initiation and queries")
@RestController
@RequestMapping("/api/orders")
@RequiredArgsConstructor
public class OrderController {

    private final OrderService orderService;
    private final OrderQueryService query;

    @Operation(
            summary = "Initiate order",
            description = "Creates a new order with PENDING status. Validations: price > 0; " +
                    "supplier and consumer must be different and active; business key (title, supplier, consumer) must be unique; " +
                    "may return 409 if consumer profit threshold would be exceeded."
    )
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, UUID> create(@Valid @RequestBody CreateOrderDto dto) {
        UUID id = orderService.initiate(dto);
        return Map.of("id", id);
    }

    @Operation(
            summary = "Get order by ID",
            description = "Returns order with current status and timestamps."
    )
    @GetMapping("/{id}")
    public OrderResponse get(@PathVariable UUID id) {
        return query.get(id);
    }

    @Operation(
            summary = "List orders by client",
            description = "Returns orders where the given client participates either as supplier or consumer."
    )
    @GetMapping("/by-client/{clientId}")
    public Page<OrderResponse> byClient(@PathVariable UUID clientId,
                                        @PageableDefault(size = Constant.PAGEABLE_SIZE_DEFAULT) Pageable pageable) {
        return query.byClient(clientId, pageable);
    }
}

