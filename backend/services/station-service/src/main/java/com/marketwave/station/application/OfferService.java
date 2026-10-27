package com.marketwave.station.application;

import com.marketwave.commons.core.error.BusinessRuleException;
import com.marketwave.commons.core.error.NotFoundException;
import com.marketwave.commons.security.AuthenticatedUser;
import com.marketwave.station.application.StationViews.OfferView;
import com.marketwave.station.domain.Offer;
import com.marketwave.station.domain.OfferRepository;
import com.marketwave.station.domain.Station;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** A station owner's offers: running ones show on the station and as a tag in the finder. */
@Service
public class OfferService {

    private final StationService stations;
    private final OfferRepository offers;
    private final Clock clock;

    public OfferService(StationService stations, OfferRepository offers, Clock clock) {
        this.stations = stations;
        this.offers = offers;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<OfferView> list(AuthenticatedUser owner, UUID stationId) {
        Station station = stations.owned(owner, stationId);
        LocalDate today = today();
        return offers.findByStationIdOrderByStartsOnDesc(station.getId()).stream()
                .map(offer -> OfferView.of(offer, today)).toList();
    }

    @Transactional
    public OfferView create(AuthenticatedUser owner, UUID stationId, Offer.Details details) {
        Station station = stations.owned(owner, stationId);
        LocalDate today = today();
        if (offers.findCurrent(station.getId(), today).size() >= Offer.MAX_ACTIVE) {
            throw new BusinessRuleException("TOO_MANY_OFFERS", "A station runs at most " + Offer.MAX_ACTIVE + " offers at a time");
        }
        return OfferView.of(offers.save(new Offer(station.getId(), details, today)), today);
    }

    @Transactional
    public OfferView update(AuthenticatedUser owner, UUID stationId, UUID offerId, Offer.Details details) {
        Offer offer = offer(owner, stationId, offerId);
        offer.update(details, today());
        return OfferView.of(offer, today());
    }

    @Transactional
    public void delete(AuthenticatedUser owner, UUID stationId, UUID offerId) {
        offers.delete(offer(owner, stationId, offerId));
    }

    private Offer offer(AuthenticatedUser owner, UUID stationId, UUID offerId) {
        Station station = stations.owned(owner, stationId);
        return offers.findByIdAndStationId(offerId, station.getId()).orElseThrow(() -> new NotFoundException("Offer", offerId));
    }

    private LocalDate today() {
        return clock.instant().atZone(Station.ZONE).toLocalDate();
    }
}
