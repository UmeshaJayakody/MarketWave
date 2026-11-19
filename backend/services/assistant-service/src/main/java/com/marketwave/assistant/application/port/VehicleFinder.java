package com.marketwave.assistant.application.port;

import com.marketwave.assistant.domain.Card;

import java.util.List;

/** Vehicles for sale matching some words (search-service), for answers when the model can't help. */
public interface VehicleFinder {

    List<Card.Vehicle> find(String words, int limit);
}
