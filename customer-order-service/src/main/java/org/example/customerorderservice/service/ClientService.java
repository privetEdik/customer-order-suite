package org.example.customerorderservice.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.example.customerorderservice.constant.Constant;
import org.example.customerorderservice.dto.*;
import org.example.customerorderservice.dto.request.CreateClientRequest;
import org.example.customerorderservice.dto.request.UpdateClientRequest;
import org.example.customerorderservice.dto.response.ClientResponse;
import org.example.customerorderservice.entity.Client;
import org.example.customerorderservice.entity.ClientProfitView;
import org.example.customerorderservice.exception.BadRequestException;
import org.example.customerorderservice.exception.ConflictException;
import org.example.customerorderservice.exception.NotFoundException;
import org.example.customerorderservice.repositories.ClientProfitViewRepository;
import org.example.customerorderservice.repositories.ClientRepository;
import org.example.customerorderservice.repositories.OrderRepository;
import org.example.customerorderservice.spec.ClientSpecifications;
import org.springframework.data.domain.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class ClientService {
    private final ClientRepository clients;
    private final ClientProfitViewRepository profits;
    private final OrderRepository orders;

    private static final String CLIENT_NOT_FOUND = "Client not found";

    @Transactional
    public ClientResponse create(CreateClientRequest req) {
        if (clients.existsByEmailIgnoreCase(req.email())) {
            log.error("Client with email {} already exists", req.email());
            throw new ConflictException("Email already exists");
        }
        Client client = new Client();
        client.setName(req.name());
        client.setEmail(req.email());
        client.setAddress(req.address());
        client.setActive(true);
        client.setCreatedAt(OffsetDateTime.now(ZoneOffset.UTC));

        return toDto(clients.save(client));
    }

    @Transactional(readOnly = true)
    public ClientResponse get(UUID id) {
        return toDto(clients.findById(id).orElseThrow(() -> new NotFoundException(CLIENT_NOT_FOUND)));
    }

    @Transactional
    public ClientResponse update(UUID id, UpdateClientRequest req) {
        Client client = clients.findById(id).orElseThrow(() -> new NotFoundException(CLIENT_NOT_FOUND));

        if (clients.existsByEmailIgnoreCaseAndIdNot(req.email(), id)) {
            log.error("Client with email {} already exists don't update ", req.email());
            throw new ConflictException("Email already used by another client");
        }
        client.setName(req.name());
        client.setEmail(req.email());
        client.setAddress(req.address());

        return toDto(client);
    }

    @Transactional
    public void deactivate(UUID id) {
        Client client = clients.findById(id).orElseThrow(() -> new NotFoundException(CLIENT_NOT_FOUND));
        if (!client.isActive()) return;

        var now = OffsetDateTime.now(ZoneOffset.UTC);
        client.setActive(false);
        client.setDeactivatedAt(now);

        int killed = orders.bulkRejectPendingByClient(id, now);
        log.info("Client {} deactivated, cancelled {} PENDING orders", id, killed);
    }

    @Transactional
    public void activate(UUID id) {
        Client client = clients.findById(id).orElseThrow(() -> new NotFoundException(CLIENT_NOT_FOUND));
        if (client.isActive()) return;
        client.setActive(true);
        client.setDeactivatedAt(null);
    }

    @Transactional(readOnly = true)
    public Page<ClientResponse> search(String keyword, Boolean onlyActive, Pageable pageable) {
        if (keyword != null && !keyword.trim().isEmpty() && keyword.trim().length() < Constant.KEYWORD_MIN_SIZE)
            throw new BadRequestException("Query must be at least " + Constant.KEYWORD_MIN_SIZE + " chars");
        var spec = ClientSpecifications.keyword(keyword).and(ClientSpecifications.active(onlyActive));
        return clients.findAll(spec, pageable).map(ClientService::toDto);
    }

    @Transactional(readOnly = true)
    public ClientProfit profitOf(UUID clientId) {
        Client client = clients.findById(clientId).orElseThrow(() -> new NotFoundException(CLIENT_NOT_FOUND));
        BigDecimal profit = profits.findById(client.getId()).map(ClientProfitView::getProfit).orElse(BigDecimal.ZERO);
        return new ClientProfit(client.getId(), profit);
    }

    @Transactional(readOnly = true)
    public Page<ClientProfit> findByProfitRange(BigDecimal min,
                                                BigDecimal max,
                                                Pageable pageable) {
        return profits.findByProfitBetween(min, max, pageable)
                .map(clientProfitView -> new ClientProfit(clientProfitView.getClientId(), clientProfitView.getProfit()));
    }

    private static ClientResponse toDto(Client client) {
        return new ClientResponse(
                client.getId(), client.getName(), client.getEmail(), client.getAddress(),
                client.isActive(), client.getDeactivatedAt(), client.getCreatedAt()
        );
    }
}

