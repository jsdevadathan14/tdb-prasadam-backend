package com.tdb.prasadam.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.tdb.prasadam.support.ApiTestBase;
import com.tdb.prasadam.support.FixedClockConfig;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

class OrderApiTest extends ApiTestBase {

    private static final String ORDERS = "/api/temples/1/orders";
    private static final LocalDate TODAY = FixedClockConfig.NOW.toLocalDate();

    private long aravana;
    private long appam;

    @BeforeEach
    void seedItems() {
        cleanDatabase();
        aravana = insertItem(1, "Aravana", "100.00", true);
        appam = insertItem(1, "Appam", "50.00", true);
    }

    @Test
    @DisplayName("P1-AC1: 2 Aravana at 100 and 1 Appam at 50 total 250")
    void computesTotal() throws Exception {
        long id = idOf(place(order(line(aravana, 2), line(appam, 1)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.totalAmount").value(250.00))
                .andExpect(jsonPath("$.items[*].lineTotal", contains(200.00, 50.00))));

        assertThat(jdbc.queryForObject("SELECT total_amount FROM prasadam_orders WHERE id = ?", BigDecimal.class, id))
                .isEqualByComparingTo("250.00");
    }

    @Test
    @DisplayName("P1-AC2: an order for an inactive item is rejected and nothing is stored")
    void rejectsInactiveItem() throws Exception {
        long payasam = insertItem(1, "Payasam", "80.00", false);

        place(order(line(aravana, 1), line(payasam, 1)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(containsString("Payasam")));

        assertNothingStored();
    }

    @Test
    @DisplayName("P1-AC3: a placed order can be read back by id with everything it recorded")
    void getsOrderById() throws Exception {
        long id = idOf(place(order(line(aravana, 2))).andExpect(status().isCreated()));

        mvc.perform(get("/api/orders/" + id)).andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.templeId").value(1))
                .andExpect(jsonPath("$.devoteeName").value("Lakshmi"))
                .andExpect(jsonPath("$.phone").value("9876543210"))
                .andExpect(jsonPath("$.collectionCounter").value("Pamba"))
                .andExpect(jsonPath("$.collectionDate").value(TODAY.toString()))
                .andExpect(jsonPath("$.status").value("PLACED"))
                .andExpect(jsonPath("$.placedAt").value("2026-01-05T03:30:00Z"))
                .andExpect(jsonPath("$.items", hasSize(1)))
                .andExpect(jsonPath("$.items[0].itemName").value("Aravana"))
                .andExpect(jsonPath("$.items[0].quantity").value(2));
    }

    @Test
    @DisplayName("Paise add up exactly")
    void computesPaiseExactly() throws Exception {
        long unniyappam = insertItem(1, "Unniyappam", "33.35", true);
        long vada = insertItem(1, "Vada", "0.10", true);

        place(order(line(unniyappam, 3), line(vada, 3)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.totalAmount").value(100.35));
    }

    @Test
    @DisplayName("A later change to the item's name or price does not alter an existing order")
    void keepsPriceAtOrderTime() throws Exception {
        long id = idOf(place(order(line(aravana, 2))));
        jdbc.update("UPDATE prasadam_items SET price = 175.00, name = 'Aravana Payasam' WHERE id = ?", aravana);

        mvc.perform(get("/api/orders/" + id)).andExpect(status().isOk())
                .andExpect(jsonPath("$.totalAmount").value(200.00))
                .andExpect(jsonPath("$.items[0].unitPrice").value(100.00))
                .andExpect(jsonPath("$.items[0].itemName").value("Aravana"));
    }

    @Test
    @DisplayName("400: every missing order field is reported")
    void reportsMissingFields() throws Exception {
        place(Map.of()).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[*].field",
                        contains("collectionCounter", "collectionDate", "devoteeName", "items", "phone")));
    }

    @Test
    @DisplayName("400: a quantity below 1 or not a whole number")
    void rejectsBadQuantity() throws Exception {
        place(order(line(aravana, 0))).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("items[0].quantity"));
        place(order(Map.of("itemId", aravana, "quantity", 1.5))).andExpect(status().isBadRequest());
        assertNothingStored();
    }

    @Test
    @DisplayName("400: a null entry in the items list")
    void rejectsNullLine() throws Exception {
        Map<String, Object> body = order();
        body.put("items", java.util.Arrays.asList((Object) null));
        place(body).andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("400: a collection date in the past; today is accepted")
    void rejectsPastDate() throws Exception {
        Map<String, Object> body = order(line(aravana, 1));
        body.put("collectionDate", TODAY.minusDays(1).toString());

        place(body).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("collectionDate"));
        place(order(line(aravana, 1))).andExpect(status().isCreated());
    }

    @Test
    @DisplayName("400: an invalid phone number")
    void rejectsBadPhone() throws Exception {
        Map<String, Object> body = order(line(aravana, 1));
        body.put("phone", "12345");

        place(body).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("phone"));
    }

    @Test
    @DisplayName("400: the same item listed twice")
    void rejectsDuplicateItem() throws Exception {
        place(order(line(aravana, 1), line(aravana, 2))).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("items[1].itemId"));
    }

    @Test
    @DisplayName("404: unknown temple, item or order, or another temple's item")
    void notFound() throws Exception {
        long otherTemples = insertItem(2, "Ezhara Payasam", "60.00", true);

        mvc.perform(post("/api/temples/999/orders").contentType(MediaType.APPLICATION_JSON)
                .content(toJson(order(line(aravana, 1))))).andExpect(status().isNotFound());
        place(order(line(999_999, 1))).andExpect(status().isNotFound());
        place(order(line(otherTemples, 1))).andExpect(status().isNotFound());
        mvc.perform(get("/api/orders/999999")).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Order 999999 not found"));
        assertNothingStored();
    }

    private void assertNothingStored() {
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM prasadam_orders", Long.class)).isZero();
    }

    private ResultActions place(Map<String, Object> body) throws Exception {
        return mvc.perform(post(ORDERS).contentType(MediaType.APPLICATION_JSON).content(toJson(body)));
    }

    @SafeVarargs
    private static Map<String, Object> order(Map<String, Object>... lines) {
        Map<String, Object> body = new HashMap<>();
        body.put("devoteeName", " Lakshmi ");
        body.put("phone", "+91 98765 43210");
        body.put("collectionCounter", "Pamba");
        body.put("collectionDate", TODAY.toString());
        body.put("items", List.of(lines));
        return body;
    }

    private static Map<String, Object> line(long itemId, int quantity) {
        return Map.of("itemId", itemId, "quantity", quantity);
    }

    private long insertItem(long templeId, String name, String price, boolean active) {
        jdbc.update("INSERT INTO prasadam_items (temple_id, name, price, active) VALUES (?, ?, ?, ?)",
                templeId, name, new BigDecimal(price), active);
        return jdbc.queryForObject("SELECT id FROM prasadam_items WHERE temple_id = ? AND name = ?",
                Long.class, templeId, name);
    }

    private static long idOf(ResultActions result) throws Exception {
        return JsonPath.<Number>read(result.andReturn().getResponse().getContentAsString(), "$.id").longValue();
    }
}
