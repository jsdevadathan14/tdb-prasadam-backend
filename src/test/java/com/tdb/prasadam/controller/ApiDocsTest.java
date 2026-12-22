package com.tdb.prasadam.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.tdb.prasadam.support.ApiTestBase;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ApiDocsTest extends ApiTestBase {

    @Test
    @DisplayName("The OpenAPI document describes the item and order endpoints")
    void describesEndpoints() throws Exception {
        mvc.perform(get("/v3/api-docs")).andExpect(status().isOk())
                .andExpect(jsonPath("$.info.title").value("Prasadam Pre-order Service"))
                .andExpect(jsonPath("$.paths['/api/temples/{templeId}/items'].post").exists())
                .andExpect(jsonPath("$.paths['/api/temples/{templeId}/orders'].post").exists())
                .andExpect(jsonPath("$.paths['/api/orders/{orderId}'].get").exists());
    }

    @Test
    @DisplayName("Swagger UI is served")
    void servesSwaggerUi() throws Exception {
        mvc.perform(get("/swagger-ui.html")).andExpect(status().isFound())
                .andExpect(redirectedUrl("/swagger-ui/index.html"));
        mvc.perform(get("/swagger-ui/index.html")).andExpect(status().isOk());
    }
}
