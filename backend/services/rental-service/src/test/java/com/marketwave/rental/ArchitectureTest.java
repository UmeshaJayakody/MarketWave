package com.marketwave.rental;

import com.marketwave.commons.test.LayeredArchitectureRules;
import com.tngtech.archunit.core.domain.JavaClasses;
import org.junit.jupiter.api.Test;

class ArchitectureTest {

    private static final String BASE = "com.marketwave.rental";
    private final JavaClasses classes = LayeredArchitectureRules.importService(BASE);

    @Test
    void layersOnlyDependInward() {
        LayeredArchitectureRules.layering(BASE).check(classes);
    }

    @Test
    void domainDoesNotDependOnWebOrMessaging() {
        LayeredArchitectureRules.domainIsFrameworkFree(BASE).check(classes);
    }
}
