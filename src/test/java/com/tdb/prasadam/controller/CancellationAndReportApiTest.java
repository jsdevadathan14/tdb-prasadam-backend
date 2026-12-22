package com.tdb.prasadam.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.tdb.prasadam.support.ApiTestBase;
import com.tdb.prasadam.support.FixedClockConfig;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

class CancellationAndReportApiTest extends ApiTestBase {

    private static final LocalDate TODAY = FixedClockConfig.NOW.toLocalDate();
    /** Collected on another day, so a report by collection date would fail these tests. */
    private static final LocalDate COLLECTION_DATE = TODAY.plusDays(5);

    @BeforeEach
    void clean() {
        cleanDatabase();
    }

    @Test
    @DisplayName("P4-AC1: a cancelled order leaves the report and its daily limit becomes available again")
    void cancellingFreesLimitAndLeavesReport() throws Exception {
        long aravana = insertItem(1, "Aravana", "100.00", 5);
        long cancelled = place(1, line(aravana, 5));
        placing(1, line(aravana, 1)).andExpect(status().isConflict());

        cancel(cancelled).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("CANCELLED"));

        report(1, TODAY).andExpect(jsonPath("$.totalAmount").value(0.00)).andExpect(jsonPath("$.items", hasSize(0)));
        place(1, line(aravana, 5));
        placing(1, line(aravana, 1)).andExpect(status().isConflict());
        report(1, TODAY).andExpect(jsonPath("$.totalAmount").value(500.00))
                .andExpect(jsonPath("$.items[0].quantity").value(5));
    }

    @Test
    @DisplayName("P4-AC2: an order placed at 00:15 IST counts on that date, and each midnight splits the days exactly")
    void countsByIstDay() throws Exception {
        long aravana = insertItem(1, "Aravana", "1.00", null);
        placeAt("2026-01-04T23:59:59.999999+05:30", aravana, 1);
        placeAt("2026-01-05T00:00:00+05:30", aravana, 10);
        placeAt("2026-01-05T00:15:00+05:30", aravana, 100);
        placeAt("2026-01-05T23:59:59.999999+05:30", aravana, 1000);
        placeAt("2026-01-06T00:00:00+05:30", aravana, 5000);

        report(1, LocalDate.parse("2026-01-04")).andExpect(jsonPath("$.items[0].quantity").value(1));
        report(1, LocalDate.parse("2026-01-05")).andExpect(jsonPath("$.items[0].quantity").value(1110));
        report(1, LocalDate.parse("2026-01-06")).andExpect(jsonPath("$.items[0].quantity").value(5000));
    }

    @Test
    @DisplayName("P4-AC3: the total equals the sum of the item totals and of the orders, to the paisa")
    void totalsMatchToThePaisa() throws Exception {
        long unniyappam = insertItem(1, "Unniyappam", "33.35", null);
        long vada = insertItem(1, "Vada", "0.10", null);
        place(1, line(unniyappam, 3), line(vada, 7));
        jdbc.update("UPDATE prasadam_items SET price = 41.99, name = 'Special Unniyappam' WHERE id = ?", unniyappam);
        place(1, line(unniyappam, 1));

        JsonNode report = json.readTree(report(1, TODAY)
                .andExpect(jsonPath("$.items[*].itemName", contains("Special Unniyappam", "Vada")))
                .andExpect(jsonPath("$.items[*].quantity", contains(4, 7)))
                .andReturn().getResponse().getContentAsString());

        BigDecimal itemSum = BigDecimal.ZERO;
        for (JsonNode item : report.get("items")) {
            itemSum = itemSum.add(new BigDecimal(item.get("totalAmount").asText()));
        }
        BigDecimal total = new BigDecimal(report.get("totalAmount").asText());
        assertThat(total).isEqualByComparingTo("142.74").isEqualByComparingTo(itemSum)
                .isEqualByComparingTo(jdbc.queryForObject("SELECT SUM(total_amount) FROM prasadam_orders", BigDecimal.class));
    }

    @Test
    @DisplayName("A cancelled order records when it was cancelled; a placed one has no cancellation time")
    void recordsCancellationTime() throws Exception {
        long order = place(1, line(insertItem(1, "Aravana", "100.00", null), 1));
        mvc.perform(get("/api/orders/" + order)).andExpect(jsonPath("$.cancelledAt").isEmpty());

        String now = FixedClockConfig.NOW.atZone(FixedClockConfig.ZONE).toInstant().toString();
        cancel(order).andExpect(jsonPath("$.cancelledAt").value(now));
        mvc.perform(get("/api/orders/" + order)).andExpect(jsonPath("$.cancelledAt").value(now));
    }

    @Test
    @DisplayName("The report covers one temple only")
    void reportsOneTemple() throws Exception {
        long aravana = insertItem(1, "Aravana", "100.00", null);
        long payasam = insertItem(2, "Payasam", "60.00", null);
        place(1, line(aravana, 1));
        place(2, line(payasam, 1));

        report(2, TODAY).andExpect(jsonPath("$.totalAmount").value(60.00))
                .andExpect(jsonPath("$.items[*].itemName", contains("Payasam")));
    }

    @Test
    @DisplayName("409: an order can be cancelled only once, even by simultaneous requests")
    void cancelsOnce() throws Exception {
        long order = place(1, line(insertItem(1, "Aravana", "100.00", 5), 1));
        int requests = 8;
        ExecutorService pool = Executors.newFixedThreadPool(requests);
        CountDownLatch start = new CountDownLatch(1);
        List<Integer> statuses = new ArrayList<>();
        try {
            List<Future<Integer>> results = new ArrayList<>();
            for (int i = 0; i < requests; i++) {
                results.add(pool.submit(() -> {
                    start.await();
                    return cancel(order).andReturn().getResponse().getStatus();
                }));
            }
            start.countDown();
            for (Future<Integer> result : results) {
                statuses.add(result.get(30, TimeUnit.SECONDS));
            }
        } finally {
            pool.shutdownNow();
        }

        assertThat(statuses).containsOnly(200, 409);
        assertThat(Collections.frequency(statuses, 200)).isEqualTo(1);
        cancel(order).andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Order " + order + " is already cancelled"));
    }

    @Test
    @DisplayName("404 for an unknown order or temple, 400 for a missing or invalid date")
    void rejectsBadRequests() throws Exception {
        cancel(999_999).andExpect(status().isNotFound());
        mvc.perform(get("/api/temples/999/reports/daily-collection").param("date", "2026-01-05"))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/temples/1/reports/daily-collection")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("date"));
        mvc.perform(get("/api/temples/1/reports/daily-collection").param("date", "05-01-2026"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("date"));
    }

    private ResultActions cancel(long orderId) throws Exception {
        return mvc.perform(post("/api/orders/" + orderId + "/cancel"));
    }

    private ResultActions report(long templeId, LocalDate date) throws Exception {
        return mvc.perform(get("/api/temples/" + templeId + "/reports/daily-collection").param("date", date.toString()))
                .andExpect(status().isOk());
    }

    private void placeAt(String placedAt, long itemId, int quantity) throws Exception {
        long id = place(1, line(itemId, quantity));
        jdbc.update("UPDATE prasadam_orders SET placed_at = ? WHERE id = ?", OffsetDateTime.parse(placedAt), id);
    }

    @SafeVarargs
    private long place(long templeId, Map<String, Object>... lines) throws Exception {
        String body = placing(templeId, lines).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return json.readTree(body).get("id").asLong();
    }

    @SafeVarargs
    private ResultActions placing(long templeId, Map<String, Object>... lines) throws Exception {
        return mvc.perform(post("/api/temples/" + templeId + "/orders").contentType(MediaType.APPLICATION_JSON)
                .content(toJson(Map.of("devoteeName", "Lakshmi", "phone", "9876543210", "collectionCounter", "Pamba",
                        "collectionDate", COLLECTION_DATE.toString(), "items", List.of(lines)))));
    }

    private static Map<String, Object> line(long itemId, int quantity) {
        return Map.of("itemId", itemId, "quantity", quantity);
    }

    private long insertItem(long templeId, String name, String price, Integer dailyLimit) {
        jdbc.update("INSERT INTO prasadam_items (temple_id, name, price, active, daily_limit) VALUES (?, ?, ?, TRUE, ?)",
                templeId, name, new BigDecimal(price), dailyLimit);
        return jdbc.queryForObject("SELECT id FROM prasadam_items WHERE temple_id = ? AND name = ?",
                Long.class, templeId, name);
    }
}
