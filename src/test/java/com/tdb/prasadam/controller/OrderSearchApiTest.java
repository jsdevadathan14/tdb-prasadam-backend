package com.tdb.prasadam.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.jayway.jsonpath.JsonPath;
import com.tdb.prasadam.support.ApiTestBase;
import jakarta.persistence.EntityManagerFactory;
import java.sql.Date;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.stream.Stream;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;

class OrderSearchApiTest extends ApiTestBase {

    private static final String LAKSHMI = "9876543210";
    private static final String RAVI = "9123456780";
    private static final String DAY_1 = "2026-01-10";
    private static final String DAY_2 = "2026-01-11";

    @Autowired
    private EntityManagerFactory entityManagerFactory;

    private long aravana;

    @BeforeEach
    void seedItem() {
        cleanDatabase();
        jdbc.update("INSERT INTO prasadam_items (temple_id, name, price, active) VALUES (1, 'Aravana', 100, TRUE)");
        aravana = jdbc.queryForObject("SELECT id FROM prasadam_items", Long.class);
    }

    @ParameterizedTest
    @CsvSource({"9876543210", "+919876543210", "098765 43210"})
    @DisplayName("P2-AC1: searching by phone returns only that devotee's orders, however the number is typed")
    void searchesByPhone(String typed) throws Exception {
        long first = insertOrder(1, LAKSHMI, DAY_1, "PLACED");
        insertOrder(1, RAVI, DAY_1, "PLACED");
        long second = insertOrder(1, LAKSHMI, DAY_2, "CANCELLED");
        insertOrder(2, LAKSHMI, DAY_1, "PLACED");

        assertThat(ids(search("phone", typed))).containsExactly(first, second);
    }

    @Test
    @DisplayName("P2-AC1: an unencoded + in the URL still finds the devotee")
    void searchesByPhoneWithUnencodedPlus() throws Exception {
        long order = insertOrder(1, LAKSHMI, DAY_1, "PLACED");

        // What a server receives for ?phone=+919876543210
        assertThat(ids(search("phone", " 919876543210"))).containsExactly(order);
    }

    @Test
    @DisplayName("P2-AC2: page 2 continues page 1 with no repeats or gaps, even when an order arrives in between")
    void pagesWithoutRepeatsOrGaps() throws Exception {
        List<Long> all = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            all.add(insertOrder(1, LAKSHMI, DAY_1, "PLACED"));
        }

        String page1 = search("page", "0", "size", "2");
        all.add(insertOrder(1, RAVI, DAY_1, "PLACED"));
        String page2 = search("page", "1", "size", "2");
        String page3 = search("page", "2", "size", "2");
        String page4 = search("page", "3", "size", "2");

        List<Long> read = new ArrayList<>(ids(page1));
        read.addAll(ids(page2));
        read.addAll(ids(page3));
        assertThat(read).containsExactlyElementsOf(all);
        assertThat(ids(page4)).isEmpty();
        assertThat(JsonPath.<Integer>read(page2, "$.page")).isEqualTo(1);
        assertThat(JsonPath.<Integer>read(page2, "$.size")).isEqualTo(2);
        assertThat(JsonPath.<Integer>read(page2, "$.totalElements")).isEqualTo(6);
        assertThat(JsonPath.<Integer>read(page2, "$.totalPages")).isEqualTo(3);
    }

    @Test
    @DisplayName("Collection date and status filter alone and together, within one temple")
    void filtersByDateAndStatus() throws Exception {
        long placedDay1 = insertOrder(1, LAKSHMI, DAY_1, "PLACED");
        long cancelledDay1 = insertOrder(1, RAVI, DAY_1, "CANCELLED");
        long placedDay2 = insertOrder(1, RAVI, DAY_2, "PLACED");
        insertOrder(2, RAVI, DAY_1, "PLACED");

        assertThat(ids(search())).containsExactly(placedDay1, cancelledDay1, placedDay2);
        assertThat(ids(search("collectionDate", DAY_1))).containsExactly(placedDay1, cancelledDay1);
        assertThat(ids(search("status", "PLACED"))).containsExactly(placedDay1, placedDay2);
        assertThat(ids(search("collectionDate", DAY_1, "status", "PLACED"))).containsExactly(placedDay1);
        assertThat(ids(search("collectionDate", DAY_1, "status", "PLACED", "phone", RAVI))).isEmpty();
    }

    @Test
    @DisplayName("Each order comes with its items, without one query per order")
    void loadsItemsInOneBatch() throws Exception {
        for (int i = 0; i < 10; i++) {
            insertOrder(1, LAKSHMI, DAY_1, "PLACED");
        }
        Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        statistics.setStatisticsEnabled(true);
        try {
            statistics.clear();
            String page = search("size", "10");
            assertThat(JsonPath.<List<String>>read(page, "$.content[*].items[0].itemName")).hasSize(10);
            // temple, orders, count and one batch of lines
            assertThat(statistics.getPrepareStatementCount()).isLessThanOrEqualTo(4);
        } finally {
            statistics.setStatisticsEnabled(false);
        }
    }

    @ParameterizedTest
    @CsvSource({"page,-1", "page,1000001", "size,0", "size,101", "page,abc", "status,LOST", "phone,12345",
            "collectionDate,10-01-2026"})
    @DisplayName("400: an invalid search parameter is named")
    void rejectsInvalidParameters(String name, String value) throws Exception {
        mvc.perform(get("/api/temples/1/orders").param(name, value))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value(name));
    }

    @Test
    @DisplayName("The furthest page allowed is an empty page, not an error")
    void acceptsFurthestPage() throws Exception {
        assertThat(ids(search("page", "1000000", "size", "100"))).isEmpty();
    }

    @Test
    @DisplayName("404: searching an unknown temple")
    void unknownTemple() throws Exception {
        mvc.perform(get("/api/temples/999/orders")).andExpect(status().isNotFound());
    }

    static Stream<Arguments> commonSearches() {
        String phone = "9000000044";
        Date day = Date.valueOf("2026-02-01");
        return Stream.of(
                arguments("IDX_PRASADAM_ORDERS_TEMPLE_DATE:", true,
                        new String[] {"collectionDate", day.toString()}, List.of(day)),
                arguments("IDX_PRASADAM_ORDERS_TEMPLE_DATE_STATUS:", true,
                        new String[] {"collectionDate", day.toString(), "status", "PLACED"}, List.of(day, "PLACED")),
                arguments("IDX_PRASADAM_ORDERS_TEMPLE_STATUS:", true,
                        new String[] {"status", "CANCELLED"}, List.of("CANCELLED")),
                // With a phone (few orders) or no filter, the matching orders are sorted after the index finds them.
                arguments("IDX_PRASADAM_ORDERS_TEMPLE_PHONE:", false, new String[] {"phone", phone}, List.of(phone)),
                arguments("IDX_PRASADAM_ORDERS_TEMPLE_PHONE:", false,
                        new String[] {"phone", phone, "collectionDate", day.toString(), "status", "PLACED"},
                        List.of(day, "PLACED", phone)),
                arguments("FK_PRASADAM_ORDERS_TEMPLE_INDEX", false, new String[] {}, List.of()));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("commonSearches")
    @DisplayName("The page and count queries the app runs use an index instead of scanning the table")
    void usesIndexes(String index, boolean readsInOrder, String[] params, List<Object> filterValues) throws Exception {
        jdbc.update("""
                INSERT INTO prasadam_orders (temple_id, devotee_name, phone, collection_counter, collection_date,
                                             status, total_amount, placed_at)
                SELECT 1 + MOD(x, 2), 'Devotee', CAST(9000000000 + x AS VARCHAR), 'Pamba',
                       DATEADD(DAY, MOD(x / 2, 100), DATE '2026-01-10'),
                       CASE WHEN MOD(x, 50) = 0 THEN 'CANCELLED' ELSE 'PLACED' END, 100, CURRENT_TIMESTAMP
                FROM SYSTEM_RANGE(1, 5000)""");
        jdbc.execute("ANALYZE");

        // A page size of 1 fills the page, so the app also has to run its count query.
        List<String> queries = orderQueriesDuring(() -> search(with(params, "size", "1")));

        assertThat(queries).hasSize(2);
        assertThat(queries.get(0)).contains("order by").contains("fetch first");
        assertThat(queries.get(1)).contains("count(");
        for (String sql : queries) {
            List<Object> values = new ArrayList<>(List.of(1L));
            values.addAll(filterValues);
            boolean pageQuery = sql.contains("fetch first");
            if (pageQuery) {
                values.addAll(List.of(0, 1));
            }
            String plan = jdbc.queryForObject("EXPLAIN " + sql, String.class, values.toArray());
            assertThat(plan).contains("PUBLIC." + index).doesNotContain("tableScan");
            if (pageQuery && readsInOrder) {
                assertThat(plan).contains("/* index sorted */");
            }
        }
    }

    /** The SQL Hibernate itself runs against prasadam_orders during the action, read from its SQL log. */
    private static List<String> orderQueriesDuring(Callable<?> action) throws Exception {
        Logger sqlLog = (Logger) LoggerFactory.getLogger("org.hibernate.SQL");
        Level previous = sqlLog.getLevel();
        ListAppender<ILoggingEvent> captured = new ListAppender<>();
        captured.start();
        sqlLog.addAppender(captured);
        sqlLog.setLevel(Level.DEBUG);
        try {
            action.call();
        } finally {
            sqlLog.setLevel(previous);
            sqlLog.detachAppender(captured);
        }
        return captured.list.stream().map(ILoggingEvent::getFormattedMessage)
                .filter(sql -> sql.contains("from prasadam_orders")).toList();
    }

    private static String[] with(String[] params, String... more) {
        return Stream.concat(Stream.of(params), Stream.of(more)).toArray(String[]::new);
    }

    private String search(String... params) throws Exception {
        var request = get("/api/temples/1/orders");
        for (int i = 0; i < params.length; i += 2) {
            request.param(params[i], params[i + 1]);
        }
        return mvc.perform(request).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
    }

    private static List<Long> ids(String page) {
        return JsonPath.<List<Number>>read(page, "$.content[*].id").stream().map(Number::longValue).toList();
    }

    private long insertOrder(long templeId, String phone, String collectionDate, String status) {
        jdbc.update("""
                INSERT INTO prasadam_orders (temple_id, devotee_name, phone, collection_counter, collection_date,
                                             status, total_amount, placed_at)
                VALUES (?, 'Devotee', ?, 'Pamba', CAST(? AS DATE), ?, 100, CURRENT_TIMESTAMP)""",
                templeId, phone, collectionDate, status);
        long id = jdbc.queryForObject("SELECT MAX(id) FROM prasadam_orders", Long.class);
        jdbc.update("INSERT INTO order_lines (order_id, item_id, item_name, unit_price, quantity, line_total) "
                + "VALUES (?, ?, 'Aravana', 100, 1, 100)", id, aravana);
        return id;
    }
}
