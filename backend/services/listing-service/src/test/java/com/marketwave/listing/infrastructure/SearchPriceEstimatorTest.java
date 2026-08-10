package com.marketwave.listing.infrastructure;

import com.marketwave.listing.application.port.PriceEstimator.EstimateResult;
import com.marketwave.listing.application.port.PriceEstimator.PriceQuestion;
import com.marketwave.listing.infrastructure.search.SearchPriceEstimator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.cloud.client.circuitbreaker.CircuitBreaker;
import org.springframework.cloud.client.circuitbreaker.CircuitBreakerFactory;
import org.springframework.cloud.client.circuitbreaker.ConfigBuilder;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.support.RestClientAdapter;
import org.springframework.web.service.invoker.HttpServiceProxyFactory;

import java.util.function.Function;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

/** The HTTP interface against a mocked search-service: an answer, too little data, and search being down. */
class SearchPriceEstimatorTest {

    private static final String URL = "http://search-service/api/v1/insights/price?country=LK&brand=toyota&model=aqua"
                                      + "&year=2017&mileageKm=60000&fuel=HYBRID";
    private static final PriceQuestion AQUA = new PriceQuestion("LK", "toyota", "aqua", 2017, 60_000, "HYBRID");

    /** Runs the call and uses the fallback on any failure, as an open or failing breaker would. */
    static final class PassThroughBreakers extends CircuitBreakerFactory<Object, ConfigBuilder<Object>> {

        @Override
        public CircuitBreaker create(String id) {
            return new CircuitBreaker() {
                @Override
                public <T> T run(Supplier<T> toRun, Function<Throwable, T> fallback) {
                    try {
                        return toRun.get();
                    } catch (RuntimeException e) {
                        return fallback.apply(e);
                    }
                }
            };
        }

        @Override
        protected ConfigBuilder<Object> configBuilder(String id) {
            return () -> null;
        }

        @Override
        public void configureDefault(Function<String, Object> defaultConfiguration) {
        }
    }

    private MockRestServiceServer search;
    private SearchPriceEstimator estimator;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder().baseUrl("http://search-service");
        search = MockRestServiceServer.bindTo(builder).build();
        SearchPriceEstimator.SearchInsightsApi api = HttpServiceProxyFactory
                .builderFor(RestClientAdapter.create(builder.build())).build()
                .createClient(SearchPriceEstimator.SearchInsightsApi.class);
        estimator = new SearchPriceEstimator(api, new PassThroughBreakers());
    }

    @Test
    void anEstimate() {
        search.expect(requestTo(URL)).andRespond(withSuccess("""
                {"estimate":6780000,"low":6650000,"high":6930000,"currency":"LKR","comparables":10,
                 "basis":"10 Toyota Aqua ads from 2016 to 2018","confidence":"HIGH"}""", MediaType.APPLICATION_JSON));

        EstimateResult result = estimator.estimate(AQUA);

        assertThat(result).isInstanceOfSatisfying(EstimateResult.Available.class, available -> {
            assertThat(available.estimate().value()).isEqualByComparingTo("6780000");
            assertThat(available.estimate().basis()).isEqualTo("10 Toyota Aqua ads from 2016 to 2018");
        });
    }

    @Test
    void tooFewComparables() {
        search.expect(requestTo(URL)).andRespond(withStatus(HttpStatus.NO_CONTENT));
        assertThat(estimator.estimate(AQUA)).isInstanceOf(EstimateResult.NotEnoughData.class);
    }

    @Test
    void searchDown() {
        search.expect(requestTo(URL)).andRespond(withServerError());
        assertThat(estimator.estimate(AQUA)).isInstanceOf(EstimateResult.Unavailable.class);
    }
}
