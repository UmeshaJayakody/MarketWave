package com.marketwave.listing.application.port;

import com.marketwave.listing.domain.assist.VehicleFacts;

import java.util.Optional;

/** Drafts an ad description with a language model; empty when there is none or it failed. */
public interface DescriptionWriter {

    Optional<String> write(VehicleFacts facts);
}
