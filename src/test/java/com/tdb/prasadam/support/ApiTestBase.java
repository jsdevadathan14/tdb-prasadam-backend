package com.tdb.prasadam.support;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Clock;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Base class for API tests (controller/): the full app on in-memory H2 with Flyway, MockMvc, and the
 * Clock pinned to {@link FixedClockConfig#NOW}. Subclasses clean the tables they write in @BeforeEach.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(FixedClockConfig.class)
public abstract class ApiTestBase {

    @Autowired
    protected MockMvc mvc;

    @Autowired
    protected ObjectMapper json;

    @Autowired
    protected Clock clock;

    @Autowired
    protected JdbcTemplate jdbc;

    /** Empties every table the tests write; the seeded temples stay. */
    protected void cleanDatabase() {
        jdbc.update("DELETE FROM order_lines");
        jdbc.update("DELETE FROM prasadam_orders");
        jdbc.update("DELETE FROM prasadam_items");
    }

    protected String toJson(Object body) throws Exception {
        return json.writeValueAsString(body);
    }
}
