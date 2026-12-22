package com.tdb.prasadam.controller;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.tdb.prasadam.exception.ConflictException;
import com.tdb.prasadam.exception.NotFoundException;
import com.tdb.prasadam.support.ApiTestBase;
import com.tdb.prasadam.support.FixedClockConfig;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Every error uses the one ApiError shape. Drives GlobalExceptionHandler through a test-only controller
 * (nested in this test class, so component scanning skips it everywhere else).
 */
@Import(ErrorShapeApiTest.ProbeController.class)
class ErrorShapeApiTest extends ApiTestBase {

    @Test
    @DisplayName("400: an invalid body lists one fieldError per invalid field")
    void validationError() throws Exception {
        expectApiError(mvc.perform(post("/test-probe/items")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(Map.of("name", " ", "quantity", 0)))),
                400, "Bad Request", "/test-probe/items")
                .andExpect(jsonPath("$.message").value("Validation failed"))
                .andExpect(jsonPath("$.fieldErrors", hasSize(2)))
                .andExpect(jsonPath("$.fieldErrors[0].field").value("name"))
                .andExpect(jsonPath("$.fieldErrors[1].field").value("quantity"));
    }

    @Test
    @DisplayName("400: malformed JSON")
    void malformedJson() throws Exception {
        expectApiError(mvc.perform(post("/test-probe/items")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": ")),
                400, "Bad Request", "/test-probe/items")
                .andExpect(jsonPath("$.message").value("Request body is missing or malformed JSON"))
                .andExpect(jsonPath("$.fieldErrors", hasSize(0)));
    }

    @Test
    @DisplayName("400: a path variable of the wrong type")
    void typeMismatch() throws Exception {
        expectApiError(mvc.perform(get("/test-probe/items/abc")), 400, "Bad Request", "/test-probe/items/abc")
                .andExpect(jsonPath("$.fieldErrors[0].field").value("id"))
                .andExpect(jsonPath("$.fieldErrors[0].message").value("must be a valid Long"));
    }

    @Test
    @DisplayName("404: NotFoundException keeps its message")
    void notFound() throws Exception {
        expectApiError(mvc.perform(get("/test-probe/items/404")), 404, "Not Found", "/test-probe/items/404")
                .andExpect(jsonPath("$.message").value("Item 404 not found"));
    }

    @Test
    @DisplayName("404: an unknown URL")
    void unknownUrl() throws Exception {
        expectApiError(mvc.perform(get("/no-such-endpoint")), 404, "Not Found", "/no-such-endpoint");
    }

    @Test
    @DisplayName("405: an unsupported method keeps its status")
    void methodNotAllowed() throws Exception {
        expectApiError(mvc.perform(delete("/test-probe/boom")), 405, "Method Not Allowed", "/test-probe/boom");
    }

    @Test
    @DisplayName("409: ConflictException keeps its message")
    void conflict() throws Exception {
        expectApiError(mvc.perform(post("/test-probe/conflict")), 409, "Conflict", "/test-probe/conflict")
                .andExpect(jsonPath("$.message").value("Item already exists"));
    }

    @Test
    @DisplayName("500: an unexpected error returns a generic message and no stack trace")
    void unexpectedError() throws Exception {
        expectApiError(mvc.perform(get("/test-probe/boom")), 500, "Internal Server Error", "/test-probe/boom")
                .andExpect(jsonPath("$.message").value("Unexpected error"))
                .andExpect(content().string(not(containsString("internal secret"))))
                .andExpect(content().string(not(containsString("Exception"))))
                .andExpect(content().string(not(containsString("at com.example"))));
    }

    private ResultActions expectApiError(ResultActions result, int status, String error, String path) throws Exception {
        return result
                .andExpect(status().is(status))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.timestamp").value(FixedClockConfig.NOW.atZone(FixedClockConfig.ZONE)
                        .toInstant().toString()))
                .andExpect(jsonPath("$.status").value(status))
                .andExpect(jsonPath("$.error").value(error))
                .andExpect(jsonPath("$.message").isString())
                .andExpect(jsonPath("$.path").value(path))
                .andExpect(jsonPath("$.fieldErrors").isArray())
                .andExpect(jsonPath("$.trace").doesNotExist());
    }

    record ProbeRequest(@NotBlank String name, @Positive int quantity) {
    }

    @RestController
    @RequestMapping("/test-probe")
    static class ProbeController {

        @PostMapping("/items")
        ProbeRequest create(@Valid @RequestBody ProbeRequest request) {
            return request;
        }

        @GetMapping("/items/{id}")
        String get(@PathVariable Long id) {
            throw new NotFoundException("Item " + id + " not found");
        }

        @PostMapping("/conflict")
        String conflict() {
            throw new ConflictException("Item already exists");
        }

        @GetMapping("/boom")
        String boom() {
            throw new IllegalStateException("internal secret");
        }
    }
}
