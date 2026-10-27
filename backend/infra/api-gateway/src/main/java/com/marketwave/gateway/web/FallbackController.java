package com.marketwave.gateway.web;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

import java.net.URI;

/**
 * Where an open circuit breaker (or a timed-out call) sends the request: an immediate,
 * well-formed 503 the frontend can show as "this part of MarketWave is temporarily
 * unavailable" while the rest of the site keeps working.
 */
@RestController
@RequestMapping("/fallback")
public class FallbackController {

    @RequestMapping("/{serviceId}")
    Mono<ResponseEntity<ProblemDetail>> fallback(@PathVariable String serviceId) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.SERVICE_UNAVAILABLE,
                "This part of MarketWave is temporarily unavailable. Please try again shortly.");
        problem.setType(URI.create("https://marketwave.dev/problems/service-unavailable"));
        problem.setTitle("Service Unavailable");
        problem.setProperty("code", "SERVICE_UNAVAILABLE");
        problem.setProperty("service", serviceId);
        return Mono.just(ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .header("Retry-After", "10")
                .body(problem));
    }
}
