package com.tdb.prasadam.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.tdb.prasadam.support.ApiTestBase;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

class ItemApiTest extends ApiTestBase {

    private static final String ITEMS = "/api/temples/1/items";

    @BeforeEach
    void clean() {
        cleanDatabase();
    }

    @Test
    @DisplayName("An item is created, read, updated and listed by name")
    void managesItems() throws Exception {
        long aravana = idOf(create(ITEMS, "  Aravana ", "100").andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Aravana"))
                .andExpect(jsonPath("$.templeId").value(1))
                .andExpect(jsonPath("$.price").value(100.00))
                .andExpect(jsonPath("$.active").value(true)));
        create(ITEMS, "Appam", "50").andExpect(status().isCreated());

        mvc.perform(put(ITEMS + "/" + aravana).contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(Map.of("name", "Aravana", "price", "110.50", "active", false))))
                .andExpect(status().isOk());

        mvc.perform(get(ITEMS + "/" + aravana)).andExpect(status().isOk())
                .andExpect(jsonPath("$.price").value(110.50))
                .andExpect(jsonPath("$.active").value(false));
        mvc.perform(get(ITEMS)).andExpect(status().isOk())
                .andExpect(jsonPath("$[*].name", contains("Appam", "Aravana")));
    }

    @Test
    @DisplayName("The daily limit is optional, at least 1, and removed by an update that leaves it out")
    void managesDailyLimit() throws Exception {
        long id = idOf(mvc.perform(post(ITEMS).contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(Map.of("name", "Aravana", "price", 100, "active", true, "dailyLimit", 500))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.dailyLimit").value(500)));
        mvc.perform(put(ITEMS + "/" + id).contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(Map.of("name", "Aravana", "price", 100, "active", true, "dailyLimit", 0))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("dailyLimit"));
        mvc.perform(put(ITEMS + "/" + id).contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(Map.of("name", "Aravana", "price", 100, "active", true))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dailyLimit").isEmpty());
    }

    @Test
    @DisplayName("400: every invalid item field is reported")
    void validatesFields() throws Exception {
        mvc.perform(post(ITEMS).contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(Map.of("name", " ", "price", "10.555"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[*].field", contains("active", "name", "price")));
        create(ITEMS, "Free", "0").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors", hasSize(1)));
    }

    @Test
    @DisplayName("409: an item name is unique within its temple, ignoring case, but not across temples")
    void rejectsDuplicateName() throws Exception {
        create(ITEMS, "Aravana", "100").andExpect(status().isCreated());
        long appam = idOf(create(ITEMS, "Appam", "50").andExpect(status().isCreated()));

        create(ITEMS, "aravana", "100").andExpect(status().isConflict());
        mvc.perform(put(ITEMS + "/" + appam).contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(Map.of("name", "Aravana", "price", "50", "active", true))))
                .andExpect(status().isConflict());
        create("/api/temples/2/items", "Aravana", "100").andExpect(status().isCreated());
    }

    @Test
    @DisplayName("409: simultaneous creates of one name in different cases store exactly one item")
    void rejectsConcurrentDuplicateName() throws Exception {
        List<String> spellings = List.of("Aravana", "aravana", "ARAVANA", "aRavana", "arAvana", "araVana", "aravAna", "aravaNa");
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(spellings.size());
        List<Integer> statuses = new ArrayList<>();
        try {
            List<Future<Integer>> results = spellings.stream().map(name -> pool.submit(() -> {
                start.await();
                return create(ITEMS, name, "100").andReturn().getResponse().getStatus();
            })).toList();
            start.countDown();
            for (Future<Integer> result : results) {
                statuses.add(result.get());
            }
        } finally {
            pool.shutdownNow();
        }

        assertThat(statuses).containsOnly(201, 409).containsOnlyOnce(201);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM prasadam_items", Integer.class)).isEqualTo(1);
    }

    @Test
    @DisplayName("404: unknown temple, unknown item, or another temple's item")
    void notFound() throws Exception {
        long aravana = idOf(create(ITEMS, "Aravana", "100"));

        create("/api/temples/999/items", "Aravana", "100").andExpect(status().isNotFound());
        mvc.perform(get("/api/temples/999/items")).andExpect(status().isNotFound());
        mvc.perform(get(ITEMS + "/999999")).andExpect(status().isNotFound());
        mvc.perform(get("/api/temples/2/items/" + aravana)).andExpect(status().isNotFound());
    }

    private ResultActions create(String url, String name, String price) throws Exception {
        return mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON)
                .content(toJson(Map.of("name", name, "price", new BigDecimal(price), "active", true))));
    }

    private static long idOf(ResultActions result) throws Exception {
        return JsonPath.<Number>read(result.andReturn().getResponse().getContentAsString(), "$.id").longValue();
    }
}
