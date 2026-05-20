package com.marketwave.commons.web;

import com.marketwave.commons.core.error.BusinessRuleException;
import com.marketwave.commons.core.error.NotFoundException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ProblemDetailsExceptionHandlerTest {

    private MockMvc mvc;

    @RestController
    static class FailingController {

        record CreateRequest(@NotBlank String title) {
        }

        @GetMapping("/missing")
        void missing() {
            throw new NotFoundException("Ad", "42");
        }

        @GetMapping("/rule")
        void rule() {
            throw new BusinessRuleException("AD_ALREADY_SOLD", "A sold ad cannot be edited");
        }

        @GetMapping("/stale")
        void stale() {
            throw new OptimisticLockingFailureException("version mismatch");
        }

        @GetMapping("/boom")
        void boom() {
            throw new IllegalStateException("secret internals");
        }

        @PostMapping("/ads")
        void create(@Valid @RequestBody CreateRequest request) {
        }
    }

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(new FailingController())
                .setControllerAdvice(new ProblemDetailsExceptionHandler())
                .addFilters(new CorrelationIdFilter())
                .build();
    }

    @Test
    void notFoundCarriesStableCodeAndDetails() throws Exception {
        mvc.perform(get("/missing"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("AD_NOT_FOUND"))
                .andExpect(jsonPath("$.type").value("https://marketwave.dev/problems/ad-not-found"))
                .andExpect(jsonPath("$.id").value("42"));
    }

    @Test
    void businessRuleMapsTo422() throws Exception {
        mvc.perform(get("/rule"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("AD_ALREADY_SOLD"))
                .andExpect(jsonPath("$.detail").value("A sold ad cannot be edited"));
    }

    @Test
    void optimisticLockMapsTo409() throws Exception {
        mvc.perform(get("/stale"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("STALE_VERSION"));
    }

    @Test
    void unexpectedErrorsDoNotLeakInternals() throws Exception {
        mvc.perform(get("/boom"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value("INTERNAL_ERROR"))
                .andExpect(jsonPath("$.detail").value("Something went wrong on our side"));
    }

    @Test
    void validationErrorsListEachField() throws Exception {
        mvc.perform(post("/ads").contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.errors[0].field").value("title"));
    }

    @Test
    void echoesSafeCorrelationIdAndReplacesUnsafeOne() throws Exception {
        mvc.perform(get("/missing").header(CorrelationIdFilter.HEADER, "abc12345-trace"))
                .andExpect(header().string(CorrelationIdFilter.HEADER, "abc12345-trace"))
                .andExpect(jsonPath("$.correlationId").value("abc12345-trace"));

        mvc.perform(get("/missing").header(CorrelationIdFilter.HEADER, "bad\nvalue"))
                .andExpect(header().string(CorrelationIdFilter.HEADER,
                        org.hamcrest.Matchers.matchesPattern("[0-9a-f-]{36}")));
    }
}
