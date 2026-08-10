package com.marketwave.listing;

import com.marketwave.commons.test.IntegrationTest;
import com.marketwave.commons.test.PostgresTestConfiguration;
import com.marketwave.commons.test.RedisTestConfiguration;
import com.marketwave.listing.application.port.PriceEstimator;
import com.marketwave.listing.application.port.PriceEstimator.Estimate;
import com.marketwave.listing.application.port.PriceEstimator.EstimateResult;
import com.marketwave.listing.application.port.PriceEstimator.PriceQuestion;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** My Garage against real Postgres, with search-service's estimates stood in for. */
@IntegrationTest
@AutoConfigureMockMvc
@Import({PostgresTestConfiguration.class, RedisTestConfiguration.class})
@TestPropertySource(properties = "spring.cloud.config.enabled=false")
class GarageIntegrationTest {

    @Autowired
    private MockMvc mvc;
    @MockitoBean
    private PriceEstimator estimator;

    private final JsonMapper json = JsonMapper.builder().build();
    private final UUID owner = UUID.randomUUID();

    private static RequestPostProcessor user(UUID id) {
        return jwt().jwt(token -> token.subject(id.toString()).claim("email", id + "@example.com").claim("name", "Nimal")
                .claim("roles", List.of("BUYER")).claim("email_verified", true));
    }

    private ResultActions add(String body) throws Exception {
        return mvc.perform(post("/api/v1/garage").with(user(owner)).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    @Test
    void ownersKeepTheirVehiclesWithWhatEachIsWorth() throws Exception {
        Estimate estimate = new Estimate(new BigDecimal("6780000"), new BigDecimal("6650000"), new BigDecimal("6930000"),
                "LKR", 10, "10 Toyota Aqua ads from 2016 to 2018", "HIGH");
        when(estimator.estimate(any())).thenReturn(new EstimateResult.Available(estimate));

        // Toyota (1) Aqua: the model must belong to the make.
        add("{\"brandId\":2,\"modelId\":1,\"year\":2017}").andExpect(jsonPath("$.code").value("INVALID_MODEL"));
        add("{\"brandId\":1,\"modelId\":1,\"year\":1900}").andExpect(jsonPath("$.code").value("INVALID_YEAR"));
        String id = json.readTree(add("""
                        {"brandId":1,"modelId":1,"year":2017,"mileageKm":60000,"fuelType":"HYBRID","nickname":"Daily car"}""")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.brand").value("Toyota"))
                .andExpect(jsonPath("$.estimateStatus").value("AVAILABLE"))
                .andExpect(jsonPath("$.estimate.value").value(6780000))
                .andReturn().getResponse().getContentAsString()).get("id").asString();
        verify(estimator).estimate(new PriceQuestion("LK", "toyota", "aqua", 2017, 60_000, "HYBRID"));

        // When search-service cannot answer, the garage still shows the vehicle.
        when(estimator.estimate(any())).thenReturn(new EstimateResult.Unavailable());
        mvc.perform(get("/api/v1/garage").with(user(owner)))
                .andExpect(jsonPath("$[0].id").value(id))
                .andExpect(jsonPath("$[0].nickname").value("Daily car"))
                .andExpect(jsonPath("$[0].estimateStatus").value("UNAVAILABLE"))
                .andExpect(jsonPath("$[0].estimate").doesNotExist());

        mvc.perform(get("/api/v1/garage/" + id).with(user(UUID.randomUUID()))).andExpect(status().isNotFound());
        mvc.perform(delete("/api/v1/garage/" + id).with(user(owner))).andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/garage").with(user(owner))).andExpect(jsonPath("$.length()").value(0));
    }
}
