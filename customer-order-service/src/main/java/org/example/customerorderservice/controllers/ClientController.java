package org.example.customerorderservice.controllers;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.example.customerorderservice.dto.ClientProfit;
import org.example.customerorderservice.dto.request.CreateClientRequest;
import org.example.customerorderservice.dto.request.UpdateClientRequest;
import org.example.customerorderservice.dto.response.ClientResponse;
import org.example.customerorderservice.service.ClientService;
import org.springframework.data.domain.*;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

import static org.example.customerorderservice.constant.Constant.PAGEABLE_SIZE_DEFAULT;


@Tag(name = "Clients", description = "Client CRUD, activation and reporting")
@RestController
@RequestMapping("/api/clients")
@RequiredArgsConstructor
public class ClientController {

    private final ClientService service;

    @Operation(
            summary = "Create client",
            description = "Creates a new active client. Email must be unique (case-insensitive)."
    )
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ClientResponse create(@Valid @RequestBody CreateClientRequest req) {
        return service.create(req);
    }

    @Operation(
            summary = "Get client by ID",
            description = "Returns client basic info including activation timestamps."
    )
    @GetMapping("/{id}")
    public ClientResponse get(@PathVariable UUID id) {
        return service.get(id);
    }

    @Operation(
            summary = "Update client basic info",
            description = "Updates name/email/address. Email must be unique among other clients."
    )
    @PatchMapping("/{id}")
    public ClientResponse update(@PathVariable UUID id,
                                 @Valid @RequestBody UpdateClientRequest req) {
        return service.update(id, req);
    }


    @Operation(
            summary = "Deactivate client",
            description = "Marks the client as inactive and sets deactivatedAt timestamp."
    )
    @PatchMapping("/{id}/deactivate")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deactivate(@PathVariable UUID id) {
        service.deactivate(id);
    }

    @Operation(
            summary = "Activate client",
            description = "Marks the client as active and clears deactivatedAt."
    )
    @PatchMapping("/{id}/activate")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void activate(@PathVariable UUID id) {
        service.activate(id);
    }

    @Operation(
            summary = "Search clients",
            description = "Search by keyword (min 3 chars, optional) and filter by active flag. " +
                    "When onlyActive is null, returns both active and inactive."
    )
    @GetMapping
    public Page<ClientResponse> search(@RequestParam(required = false) String keyword,
                                       @RequestParam(required = false) Boolean onlyActive,
                                       @PageableDefault(size = PAGEABLE_SIZE_DEFAULT) Pageable pageable) {
        return service.search(keyword, onlyActive, pageable);
    }

    @Operation(
            summary = "Get client's profit",
            description = "Returns current profit for a client (usually based on PROCESSED orders view)."
    )
    @GetMapping("/{id}/profit")
    public ClientProfit profit(@PathVariable UUID id) {
        return service.profitOf(id);
    }

    @Operation(
            summary = "Find clients by profit range",
            description = "Returns clients whose profit is between the provided min and max values."
    )
    @GetMapping("/by-profit")
    public Page<ClientProfit> byProfit(@RequestParam java.math.BigDecimal min,
                                       @RequestParam java.math.BigDecimal max,
                                       @PageableDefault(size = PAGEABLE_SIZE_DEFAULT) Pageable pageable) {
        return service.findByProfitRange(min, max, pageable);
    }
}

