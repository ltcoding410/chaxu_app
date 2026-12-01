package com.chaxu;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
    "spring.datasource.url=jdbc:h2:mem:stores;MODE=MySQL;DB_CLOSE_DELAY=-1", "spring.datasource.username=sa",
    "spring.datasource.password=", "spring.datasource.driver-class-name=org.h2.Driver",
    "spring.flyway.enabled=false", "spring.sql.init.mode=always",
    "spring.sql.init.schema-locations=classpath:business-schema.sql"
})
@AutoConfigureMockMvc
class StoreLocatorIntegrationTest {
    @Autowired MockMvc mvc;

    @Test void fallsBackToPresetOrderWithoutCoordinates() throws Exception {
        mvc.perform(get("/api/stores"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.code").value("OK"))
            .andExpect(jsonPath("$.data.length()").value(5))
            .andExpect(jsonPath("$.data[0].id").value(1))
            .andExpect(jsonPath("$.data[0].name").value("茶序 · 城市花园店"))
            .andExpect(jsonPath("$.data[0].openTime").value("10:00"))
            .andExpect(jsonPath("$.data[0].closeTime").value("22:00"))
            .andExpect(jsonPath("$.data[0].status").value("OPEN"))
            .andExpect(jsonPath("$.data[0].distanceMeters").value(nullValue()))
            .andExpect(jsonPath("$.data[4].id").value(5))
            .andExpect(jsonPath("$.data[4].name").value("茶序 · 中山公园店"))
            .andExpect(jsonPath("$.data[4].distanceMeters").value(nullValue()));
    }

    @Test void sortsNearestStoreFirstWithCoordinates() throws Exception {
        // 徐家汇店坐标：用户就站在店门口，应排在第一位，且距离为 0。
        mvc.perform(get("/api/stores").param("latitude", "31.195100").param("longitude", "121.436400"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.length()").value(5))
            .andExpect(jsonPath("$.data[0].id").value(3))
            .andExpect(jsonPath("$.data[0].distanceMeters").value(0))
            .andExpect(jsonPath("$.data[1].distanceMeters").isNumber())
            .andExpect(jsonPath("$.data[2].distanceMeters").isNumber())
            .andExpect(jsonPath("$.data[3].distanceMeters").isNumber())
            .andExpect(jsonPath("$.data[4].distanceMeters").isNumber());
    }

    @Test void rejectsIncompleteOrOutOfRangeCoordinates() throws Exception {
        mvc.perform(get("/api/stores").param("latitude", "31.2"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("REQUEST_FAILED"));
        mvc.perform(get("/api/stores").param("latitude", "91").param("longitude", "121.4"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("REQUEST_FAILED"));
        mvc.perform(get("/api/stores").param("latitude", "31.2").param("longitude", "not-a-number"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
    }
}
