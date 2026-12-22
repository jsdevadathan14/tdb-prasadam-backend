package com.tdb.prasadam.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.tdb.prasadam.support.ApiTestBase;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.function.IntFunction;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

class DailyLimitApiTest extends ApiTestBase {

    private static final String DAY_1 = "2026-01-10";
    private static final String DAY_2 = "2026-01-11";

    @BeforeEach
    void clean() {
        cleanDatabase();
    }

    @Test
    @DisplayName("P3-AC1: with a limit of 5 and 4 ordered, an order for 2 is rejected and an order for 1 succeeds")
    void enforcesLimit() throws Exception {
        long aravana = insertItem("Aravana", 5);
        place(DAY_1, line(aravana, 4)).andExpect(status().isCreated());

        place(DAY_1, line(aravana, 2)).andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(containsString("(Aravana) has 1 left for 2026-01-10")));
        place(DAY_1, line(aravana, 1)).andExpect(status().isCreated());
        place(DAY_1, line(aravana, 1)).andExpect(status().isConflict());

        assertThat(quantityStored(aravana)).isEqualTo(5);
    }

    @Test
    @DisplayName("P3-AC2: of 20 simultaneous orders for 1 against a limit of 5, exactly 5 succeed")
    void holdsUnderSimultaneousOrders() throws Exception {
        long aravana = insertItem("Aravana", 5);

        List<Integer> statuses = placeAtOnce(20, i -> List.of(line(aravana, 1)));

        assertThat(Collections.frequency(statuses, 201)).isEqualTo(5);
        assertThat(Collections.frequency(statuses, 409)).isEqualTo(15);
        assertThat(quantityStored(aravana)).isEqualTo(5);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM prasadam_orders", Long.class)).isEqualTo(5);
    }

    @Test
    @DisplayName("Simultaneous orders listing the same items in opposite order all finish without a deadlock")
    void doesNotDeadlock() throws Exception {
        long aravana = insertItem("Aravana", 100);
        long appam = insertItem("Appam", 100);

        List<Integer> statuses = placeAtOnce(20, i -> i % 2 == 0
                ? List.of(line(aravana, 1), line(appam, 1))
                : List.of(line(appam, 1), line(aravana, 1)));

        assertThat(statuses).containsOnly(201);
    }

    @Test
    @DisplayName("Each collection date has its own limit")
    void countsPerCollectionDate() throws Exception {
        long aravana = insertItem("Aravana", 5);

        place(DAY_1, line(aravana, 5)).andExpect(status().isCreated());
        place(DAY_2, line(aravana, 5)).andExpect(status().isCreated());
        place(DAY_2, line(aravana, 1)).andExpect(status().isConflict());
    }

    @Test
    @DisplayName("A cancelled order does not count towards the limit")
    void ignoresCancelledOrders() throws Exception {
        long aravana = insertItem("Aravana", 5);
        place(DAY_1, line(aravana, 5)).andExpect(status().isCreated());
        place(DAY_1, line(aravana, 1)).andExpect(status().isConflict());

        jdbc.update("UPDATE prasadam_orders SET status = 'CANCELLED'");

        place(DAY_1, line(aravana, 5)).andExpect(status().isCreated());
        place(DAY_1, line(aravana, 1)).andExpect(status().isConflict());
    }

    @Test
    @DisplayName("An item without a daily limit is unlimited")
    void allowsUnlimitedItem() throws Exception {
        long payasam = insertItem("Payasam", null);

        place(DAY_1, line(payasam, 10_000)).andExpect(status().isCreated());
        place(DAY_1, line(payasam, 10_000)).andExpect(status().isCreated());
    }

    @Test
    @DisplayName("One item over its limit rejects the whole order and uses up none of the others")
    void rejectsWholeOrder() throws Exception {
        long aravana = insertItem("Aravana", 5);
        long appam = insertItem("Appam", 1);

        place(DAY_1, line(aravana, 5), line(appam, 2)).andExpect(status().isConflict());

        assertThat(quantityStored(aravana)).isZero();
        place(DAY_1, line(aravana, 5)).andExpect(status().isCreated());
    }

    @Test
    @DisplayName("Lowering the limit below what is ordered keeps the orders and blocks new ones")
    void handlesLoweredLimit() throws Exception {
        long aravana = insertItem("Aravana", 5);
        place(DAY_1, line(aravana, 4)).andExpect(status().isCreated());
        jdbc.update("UPDATE prasadam_items SET daily_limit = 2 WHERE id = ?", aravana);

        place(DAY_1, line(aravana, 1)).andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(containsString("has 0 left")));
        assertThat(quantityStored(aravana)).isEqualTo(4);
    }

    /** Fires the orders from as many threads, released together, and returns their HTTP statuses. */
    private List<Integer> placeAtOnce(int count, IntFunction<List<Map<String, Object>>> lines) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(count);
        CountDownLatch ready = new CountDownLatch(count);
        CountDownLatch start = new CountDownLatch(1);
        try {
            List<Future<Integer>> results = new ArrayList<>();
            for (int i = 0; i < count; i++) {
                List<Map<String, Object>> orderLines = lines.apply(i);
                results.add(pool.submit(() -> {
                    ready.countDown();
                    start.await();
                    return place(DAY_1, orderLines).andReturn().getResponse().getStatus();
                }));
            }
            ready.await();
            start.countDown();
            List<Integer> statuses = new ArrayList<>();
            for (Future<Integer> result : results) {
                statuses.add(result.get(30, TimeUnit.SECONDS));
            }
            return statuses;
        } finally {
            pool.shutdownNow();
        }
    }

    @SafeVarargs
    private ResultActions place(String collectionDate, Map<String, Object>... lines) throws Exception {
        return place(collectionDate, List.of(lines));
    }

    private ResultActions place(String collectionDate, List<Map<String, Object>> lines) throws Exception {
        return mvc.perform(post("/api/temples/1/orders").contentType(MediaType.APPLICATION_JSON)
                .content(toJson(Map.of("devoteeName", "Lakshmi", "phone", "9876543210", "collectionCounter", "Pamba",
                        "collectionDate", collectionDate, "items", lines))));
    }

    private static Map<String, Object> line(long itemId, int quantity) {
        return Map.of("itemId", itemId, "quantity", quantity);
    }

    private long quantityStored(long itemId) {
        return jdbc.queryForObject("SELECT COALESCE(SUM(quantity), 0) FROM order_lines WHERE item_id = ?",
                Long.class, itemId);
    }

    private long insertItem(String name, Integer dailyLimit) {
        jdbc.update("INSERT INTO prasadam_items (temple_id, name, price, active, daily_limit) VALUES (1, ?, 100, TRUE, ?)",
                name, dailyLimit);
        return jdbc.queryForObject("SELECT id FROM prasadam_items WHERE name = ?", Long.class, name);
    }
}
