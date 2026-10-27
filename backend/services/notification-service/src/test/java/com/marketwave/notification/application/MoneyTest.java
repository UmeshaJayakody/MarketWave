package com.marketwave.notification.application;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class MoneyTest {

    @ParameterizedTest
    @CsvSource({
            "6750000.00, LKR, 'Rs 6,750,000'",
            "85000, AED, 'AED 85,000'",
            "12999.5, USD, '$13,000'",
            "1500000, INR, '₹1,500,000'"})
    void formatsPricesTheWayPeopleReadThem(String amount, String currency, String expected) {
        assertThat(Money.format(new BigDecimal(amount), currency)).isEqualTo(expected);
    }
}
