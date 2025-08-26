package org.example.scenariorunner;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.function.BooleanSupplier;

@RestController
@RequestMapping("/simulate")
public class SimulateController {

    private final RestClient http;
    private final String baseUrl;

    public SimulateController(RestClient http, @Value("${sim.base-url}") String baseUrl) {
        this.http = http;
        this.baseUrl = baseUrl;
    }

    /* === 1) N+1 одинаковых заказов по цене 1: должен создаться ровно один === */
    @PostMapping("/duplicates")
    public Map<String, Object> duplicates(@RequestParam(defaultValue = "15") int n) {
        UUID supplier = createClient("dup-supplier", unique("dup-supp") + "@ex.com");
        UUID consumer = createClient("dup-consumer", unique("dup-cons") + "@ex.com");

        String title = "dup-order";
        var futures = new ArrayList<CompletableFuture<Result>>();
        for (int i = 0; i < n; i++) {
            futures.add(CompletableFuture.supplyAsync(() ->
                    createOrder(title, supplier, consumer, BigDecimal.ONE)));
        }
        var results = futures.stream().map(CompletableFuture::join).toList();

        long created = results.stream().filter(r -> r.status.equals("CREATED")).count();
        long conflicts = results.stream().filter(r -> r.status.equals("CONFLICT")).count();
        long errors = results.stream().filter(r -> r.status.equals("ERROR")).count();

        return Map.of(
                "scenario", "duplicates",
                "baseUrl", baseUrl,
                "sent", n,
                "created", created,
                "conflicts", conflicts,
                "errors", errors
        );
    }

    /* === 2) 10 заказов с ценой 100..10 при профите -970: должен пройти только один === */
    @PostMapping("/descending")
    public Map<String, Object> descending() {
        UUID supplier = createClient("desc-supplier", unique("desc-supp") + "@ex.com");
        UUID consumer = createClient("desc-consumer", unique("desc-cons") + "@ex.com");

        // доводим покупателя до -970 (PROCESSED)
        reachProfit(consumer, new BigDecimal("-970"));
        waitUntil(() -> countPending(consumer) == 0, 20_000, 100);

        List<Integer> prices = Arrays.asList(100, 90, 80, 70, 60, 50, 40, 30, 20, 10);
        var futures = new ArrayList<CompletableFuture<Result>>();
        for (Integer p : prices) {
            String title = "desc-" + p;
            futures.add(CompletableFuture.supplyAsync(() ->
                    createOrder(title, supplier, consumer, BigDecimal.valueOf(p))));
        }
        var results = futures.stream().map(CompletableFuture::join).toList();
        long created = results.stream().filter(r -> r.status.equals("CREATED")).count();
        long rejected = results.size() - created;

        return Map.of(
                "scenario", "descending",
                "baseUrl", baseUrl,
                "sent", results.size(),
                "accepted(created)", created,
                "rejectedOrConflict", rejected
        );
    }

    /* === 3) Параллельные заказы + мгновенная деактивация покупателя === */
    @PostMapping("/deactivate-midstream")
    public Map<String, Object> deactivateMidstream(@RequestParam(defaultValue = "20") int count,
                                                   @RequestParam(defaultValue = "5") BigDecimal price) {
        UUID supplier = createClient("mid-supplier", unique("mid-supp") + "@ex.com");
        UUID consumer = createClient("mid-consumer", unique("mid-cons") + "@ex.com");

        var latch = new CountDownLatch(1);
        var futures = new ArrayList<CompletableFuture<Result>>();
        for (int i = 0; i < count; i++) {
            final int idx = i;
            futures.add(CompletableFuture.supplyAsync(() -> {
                await(latch);
                return createOrder("mid-" + idx, supplier, consumer, price);
            }));
        }

        latch.countDown();

        waitUntil(() -> countPending(consumer) >= Math.min(count, 20), 5_000, 50);

        try {
            var resp = http.patch()
                    .uri("/api/clients/{id}/deactivate", consumer)
                    .retrieve()
                    .toBodilessEntity();
            waitUntil(() -> !isActive(consumer), 5_000, 50);
            System.out.println("deactivate -> " + resp.getStatusCode()); // ожидаем 204
        } catch (org.springframework.web.client.HttpClientErrorException e) {
            System.out.println("deactivate failed: " + e.getStatusCode() + " " + e.getResponseBodyAsString());
        } catch (Exception e) {
            System.out.println("deactivate unexpected: " + e.getClass().getSimpleName() + ": " + e.getMessage());
        }

        futures.forEach(CompletableFuture::join);

// ждём пока все PENDING «разберутся» в PROCESSED/REJECTED
        waitUntil(() -> countPending(consumer) == 0, 15_000, 100);

        var page = fetchOrdersByClient(consumer, 0, 200);
        Map<String, Long> byStatus = countByStatus(page);

        return Map.of(
                "scenario", "deactivate-midstream",
                "baseUrl", baseUrl,
                "sent", count,
                "byStatus", byStatus
        );

    }

    /* === 4A) Параллельные заказы + деактивация c задержкой -> смешанный результат === */
    @PostMapping("/deactivate-with-delay")
    public Map<String, Object> deactivateWithDelay(@RequestParam(defaultValue = "20") int count,
                                                   @RequestParam(defaultValue = "5") BigDecimal price,
                                                   @RequestParam(defaultValue = "2500") long deactivateAfterMs) {
        UUID supplier = createClient("mix-supplier", unique("mix-supp") + "@ex.com");
        UUID consumer = createClient("mix-consumer", unique("mix-cons") + "@ex.com");

        var latch = new CountDownLatch(1);
        var futures = new ArrayList<CompletableFuture<Result>>();
        for (int i = 0; i < count; i++) {
            final int idx = i;
            futures.add(CompletableFuture.supplyAsync(() -> {
                await(latch);
                return createOrder("mix-" + idx, supplier, consumer, price);
            }));
        }

        // единый залп
        latch.countDown();

        // ждём, чтобы заказы успели стать PENDING (чтобы не деактивировать «слишком рано»)
        waitUntil(() -> countPending(consumer) >= Math.min(count, 10), 5_000, 50);

        // задержка перед деактивацией — управляет долей PROCESSED vs REJECTED
        sleep(deactivateAfterMs);

        // деактивация
        try {
            var resp = http.patch().uri("/api/clients/{id}/deactivate", consumer)
                    .retrieve().toBodilessEntity();
            System.out.println("deactivate -> " + resp.getStatusCode()); // 204
            waitUntil(() -> !isActive(consumer), 5_000, 50);
        } catch (Exception e) {
            System.out.println("deactivate unexpected: " + e.getClass().getSimpleName() + ": " + e.getMessage());
        }

        // дождаться всех createOrder
        futures.forEach(CompletableFuture::join);

        // ждём, пока все PENDING рассосутся
        waitUntil(() -> countPending(consumer) == 0, 25_000, 100);

        var page = fetchOrdersByClient(consumer, 0, 500);
        Map<String, Long> byStatus = countByStatus(page);

        return Map.of(
                "scenario", "deactivate-with-delay",
                "baseUrl", baseUrl,
                "sent", count,
                "delayMs", deactivateAfterMs,
                "byStatus", byStatus
        );
    }

    /* === 4B) Деактивация после первого PROCESSED -> гарантированная смесь === */
    @PostMapping("/deactivate-after-first-processed")
    public Map<String, Object> deactivateAfterFirstProcessed(@RequestParam(defaultValue = "20") int count,
                                                             @RequestParam(defaultValue = "5") BigDecimal price) {
        UUID supplier = createClient("mix2-supplier", unique("mix2-supp") + "@ex.com");
        UUID consumer = createClient("mix2-consumer", unique("mix2-cons") + "@ex.com");

        var latch = new CountDownLatch(1);
        var futures = new ArrayList<CompletableFuture<Result>>();
        for (int i = 0; i < count; i++) {
            final int idx = i;
            futures.add(CompletableFuture.supplyAsync(() -> {
                await(latch);
                return createOrder("mix2-" + idx, supplier, consumer, price);
            }));
        }

        // залп
        latch.countDown();

        // ждём появления PENDING (чтобы точно ушли в обработку)
        waitUntil(() -> countPending(consumer) >= Math.min(count, 10), 5_000, 50);

        // ждём, пока ХОТЯ БЫ ОДИН станет PROCESSED (10–12s с запасом, т.к. у тебя 1..10s задержка)
        waitUntil(() -> {
            var page = fetchOrdersByClient(consumer, 0, 500);
            return page.stream().anyMatch(o -> "PROCESSED".equals(String.valueOf(o.get("status"))));
        }, 12_000, 100);

        // как только увидели первый PROCESSED — деактивируем
        try {
            var resp = http.patch().uri("/api/clients/{id}/deactivate", consumer)
                    .retrieve().toBodilessEntity();
            System.out.println("deactivate -> " + resp.getStatusCode());
            waitUntil(() -> !isActive(consumer), 5_000, 50);
        } catch (Exception e) {
            System.out.println("deactivate unexpected: " + e.getClass().getSimpleName() + ": " + e.getMessage());
        }

        futures.forEach(CompletableFuture::join);
        waitUntil(() -> countPending(consumer) == 0, 25_000, 100);

        var page = fetchOrdersByClient(consumer, 0, 500);
        Map<String, Long> byStatus = countByStatus(page);

        return Map.of(
                "scenario", "deactivate-after-first-processed",
                "baseUrl", baseUrl,
                "sent", count,
                "byStatus", byStatus
        );
    }


    /* ===== вспомогательные ===== */

    private UUID createClient(String name, String email) {
        var req = Map.of("name", name, "email", email);
        var resp = http.post().uri("/api/clients")
                .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                .body(req)
                .retrieve()
                .body(new ParameterizedTypeReference<Map<String, Object>>() {
                });
        return UUID.fromString(resp.get("id").toString());
    }

    private Result createOrder(String title, UUID supplier, UUID consumer, BigDecimal price) {
        var req = Map.of("title", title, "supplierId", supplier, "consumerId", consumer, "price", price);
        try {
            String createOrderPath = "/api/orders";
            var m = http.post().uri(createOrderPath)
                    .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                    .body(req)
                    .retrieve() // БЕЗ onStatus(...)
                    .body(new org.springframework.core.ParameterizedTypeReference<Map<String, Object>>() {
                    });
            UUID id = m != null && m.containsKey("id") ? UUID.fromString(m.get("id").toString()) : null;
            return new Result("CREATED", id);
        } catch (org.springframework.web.client.HttpClientErrorException.Conflict e) {
            return new Result("CONFLICT", null);
        } catch (Exception e) {
            return new Result("ERROR", null);
        }
    }


    private void reachProfit(UUID consumer, BigDecimal target) {
        int maxSteps = 100;

        for (int i = 0; i < maxSteps; i++) {
            BigDecimal p = getProfit(consumer);
            long pendingNow = countPending(consumer);

            // Цель достигнута И НЕТ «висящих» PENDING
            if (p.compareTo(target) <= 0 && pendingNow == 0) return;

            // Дефицит до цели (положительное число)
            BigDecimal deficit = p.subtract(target); // p - (-970) = p+970
            if (deficit.compareTo(BigDecimal.ZERO) <= 0) {
                // профит уже <= target, просто дождёмся, пока все PENDING обнулятся
                waitUntil(() -> countPending(consumer) == 0, 20_000, 100);
                return;
            }

            // идём шагом не больше 50
            BigDecimal step = deficit.min(new BigDecimal("50"));

            UUID supplier = createClient("seed-supp-" + i, unique("seed" + i) + "@ex.com");

            // отправили сид-ордер
            createOrder("seed-" + i, supplier, consumer, step);

            // ждём, пока PROFIT уменьшится ровно на step (±1 цент для уверенности) и PENDING обнулится
            BigDecimal expected = p.subtract(step);
            waitUntil(() -> {
                BigDecimal now = getProfit(consumer);
                return now.compareTo(expected) <= 0; // могли «догнать» сразу несколькими завершениями
            }, 20_000, 100);

            waitUntil(() -> countPending(consumer) == 0, 20_000, 100);
        }
        throw new IllegalStateException("reachProfit: cannot reach target within maxSteps");
    }


    private BigDecimal getProfit(UUID clientId) {
        var m = http.get().uri("/api/clients/{id}/profit", clientId)
                .retrieve()
                .body(new ParameterizedTypeReference<Map<String, Object>>() {
                });
        return new BigDecimal(m.get("profit").toString());
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> fetchOrdersByClient(UUID clientId, int page, int size) {
        var resp = http.get().uri(uriBuilder -> uriBuilder
                        .path("/api/orders/by-client/{id}")
                        .queryParam("page", page)
                        .queryParam("size", size)
                        .build(clientId))
                .retrieve()
                .body(new ParameterizedTypeReference<Map<String, Object>>() {
                });
        return (List<Map<String, Object>>) resp.get("content");
    }

    private Map<String, Long> countByStatus(List<Map<String, Object>> orders) {
        Map<String, Long> r = new HashMap<>();
        for (var o : orders) {
            String st = String.valueOf(o.get("status"));
            r.put(st, r.getOrDefault(st, 0L) + 1);
        }
        return r;
    }

    private static String unique(String prefix) {
        return prefix + "-" + UUID.randomUUID().toString().substring(0, 8);
    }

    private static void sleep(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException ignored) {
        }
    }

    private static void await(CountDownLatch l) {
        try {
            l.await();
        } catch (InterruptedException ignored) {
        }
    }

    private record Result(String status, UUID id) {
    }

    // ждать с таймаутом
    private static void waitUntil(BooleanSupplier cond, long timeoutMs, long intervalMs) {
        long deadline = System.currentTimeMillis() + timeoutMs;
        while (System.currentTimeMillis() < deadline) {
            if (cond.getAsBoolean()) return;
            sleep(intervalMs);
        }
        throw new IllegalStateException("Timeout waiting for condition");
    }

    private long countPending(UUID clientId) {
        var orders = fetchOrdersByClient(clientId, 0, 500); // хватит для сценария
        return orders.stream().filter(o -> "PENDING".equals(String.valueOf(o.get("status")))).count();
    }

    private boolean isActive(UUID id) {
        var m = http.get().uri("/api/clients/{id}", id)
                .retrieve()
                .body(new ParameterizedTypeReference<Map<String,Object>>() {});
        return Boolean.TRUE.equals(m.get("active"));
    }

}

