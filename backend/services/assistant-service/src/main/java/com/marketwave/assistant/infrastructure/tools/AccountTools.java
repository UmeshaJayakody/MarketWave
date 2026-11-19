package com.marketwave.assistant.infrastructure.tools;

import com.marketwave.assistant.domain.Card;
import com.marketwave.assistant.infrastructure.clients.Guarded;
import com.marketwave.assistant.infrastructure.clients.HttpVehicleFinder;
import com.marketwave.assistant.infrastructure.clients.Json;
import com.marketwave.assistant.infrastructure.clients.MarketplaceApis.CommerceApi;
import com.marketwave.assistant.infrastructure.clients.MarketplaceApis.ListingApi;
import com.marketwave.assistant.infrastructure.clients.MarketplaceApis.RentalApi;
import com.marketwave.assistant.infrastructure.clients.MarketplaceApis.StationApi;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;

import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * A signed-in visitor's own things, read-only, offered to the model only when someone is signed
 * in. Each call carries the visitor's token, so the service it reaches decides what is theirs;
 * the assistant never asks for anyone else's. Phone numbers and emails are left out.
 */
@Component
public class AccountTools {

    private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("EEE d MMM, h:mm a", Locale.ENGLISH)
            .withZone(ZoneOffset.ofHoursMinutes(5, 30));
    private static final String UNREACHABLE = "That can't be read right now. Say so, and point them to their account page.";

    private final ListingApi listing;
    private final CommerceApi commerce;
    private final StationApi stations;
    private final RentalApi rentals;
    private final Guarded guarded;

    public AccountTools(ListingApi listing, CommerceApi commerce, StationApi stations, RentalApi rentals, Guarded guarded) {
        this.listing = listing;
        this.commerce = commerce;
        this.stations = stations;
        this.rentals = rentals;
        this.guarded = guarded;
    }

    @Tool(name = "mySavedVehicles", description = "The vehicles the signed-in visitor saved (hearted).")
    public String mySavedVehicles(ToolContext context) {
        ToolRun run = ToolRun.of(context);
        if (!run.lookUp("mySavedVehicles")) {
            return ToolRun.ENOUGH;
        }
        Optional<JsonNode> saved = guarded.call("listing", () -> listing.liked(run.bearer(), 12));
        if (saved.isEmpty()) {
            return UNREACHABLE;
        }
        List<JsonNode> ads = Json.items(saved.get());
        if (ads.isEmpty()) {
            return "They haven't saved any vehicles yet (the heart on an ad saves it).";
        }
        run.found(new Card.Vehicles("Your saved vehicles", ads.stream().map(HttpVehicleFinder::vehicle).toList(), "/account/saved"));
        return "Their saved vehicles, shown as cards:\n"
               + ads.stream().map(MarketplaceTools::vehicleLine).collect(Collectors.joining("\n"));
    }

    @Tool(name = "myAds", description = "The signed-in visitor's own ads and where each stands: live, waiting for review, needing a slot, turned down.")
    public String myAds(ToolContext context) {
        ToolRun run = ToolRun.of(context);
        if (!run.lookUp("myAds")) {
            return ToolRun.ENOUGH;
        }
        Optional<JsonNode> mine = guarded.call("listing", () -> listing.mine(run.bearer(), 20));
        if (mine.isEmpty()) {
            return UNREACHABLE;
        }
        List<JsonNode> ads = Json.items(mine.get());
        if (ads.isEmpty()) {
            return "They have no ads. Posting one starts at /sell.";
        }
        List<Card.Link> links = ads.stream().map(ad -> new Card.Link(Json.text(ad, "title"), adStatus(ad),
                "/seller/ads/" + Json.text(ad, "id"))).toList();
        run.found(new Card.Account("Your ads", links));
        return "Their ads, shown as a list:\n" + links.stream()
                .map(link -> "- " + link.title() + ": " + link.detail() + ", manage at " + link.href())
                .collect(Collectors.joining("\n"));
    }

    @Tool(name = "myPreorders", description = "The signed-in visitor's pre-orders: each vehicle on its way and the stage it has reached.")
    public String myPreorders(ToolContext context) {
        ToolRun run = ToolRun.of(context);
        if (!run.lookUp("myPreorders")) {
            return ToolRun.ENOUGH;
        }
        Optional<JsonNode> mine = guarded.call("commerce", () -> commerce.myPreorders(run.bearer()));
        if (mine.isEmpty()) {
            return UNREACHABLE;
        }
        List<JsonNode> preorders = Json.items(mine.get());
        if (preorders.isEmpty()) {
            return "They have no pre-orders. Vehicles taking pre-orders are tagged Pre-order in the search.";
        }
        List<Card.Link> links = preorders.stream().map(p -> new Card.Link(Json.text(p, "title"), preorderStatus(p),
                "/preorders/" + Json.text(p, "id"))).toList();
        run.found(new Card.Account("Your pre-orders", links));
        return "Their pre-orders, shown as a list:\n" + links.stream()
                .map(link -> "- " + link.title() + ": " + link.detail() + ", details at " + link.href())
                .collect(Collectors.joining("\n"));
    }

    @Tool(name = "myBookings", description = """
            The signed-in visitor's bookings: times booked at service, wash or charging stations, and vehicles \
            they asked to rent, with where each stands.""")
    public String myBookings(ToolContext context) {
        ToolRun run = ToolRun.of(context);
        if (!run.lookUp("myBookings")) {
            return ToolRun.ENOUGH;
        }
        Optional<JsonNode> stationBookings = guarded.call("station", () -> stations.myBookings(run.bearer()));
        Optional<JsonNode> rentalBookings = guarded.call("rental", () -> rentals.myBookings(run.bearer()));
        if (stationBookings.isEmpty() && rentalBookings.isEmpty()) {
            return UNREACHABLE;
        }
        List<Card.Link> links = new ArrayList<>();
        stationBookings.map(Json::items).orElse(List.of()).forEach(b -> links.add(new Card.Link(
                Json.text(b, "serviceName") + " at " + Json.text(b, "stationName"),
                Words.joined(when(Json.text(b, "startsAt")), Words.word(Json.text(b, "status")), Json.text(b, "ownerMessage")),
                "/account/bookings")));
        rentalBookings.map(Json::items).orElse(List.of()).forEach(b -> links.add(new Card.Link(
                "Renting " + Json.text(b, "vehicleTitle"),
                Words.joined(Json.text(b, "startsOn") + " to " + Json.text(b, "endsOn"), Words.word(Json.text(b, "status")),
                        Json.decimal(b, "total") == null ? null : Words.price(Json.decimal(b, "total"), "LKR") + " in all"),
                "/account/rental-bookings")));
        if (links.isEmpty()) {
            return "They have no station bookings or rental requests.";
        }
        run.found(new Card.Account("Your bookings", links));
        return "Their bookings, shown as a list:\n" + links.stream()
                .map(link -> "- " + link.title() + ": " + link.detail() + " (" + link.href() + ")")
                .collect(Collectors.joining("\n"));
    }

    @Tool(name = "myTrips", description = "The signed-in visitor's planned group trips: their days, and whether a bus has quoted or is booked.")
    public String myTrips(ToolContext context) {
        ToolRun run = ToolRun.of(context);
        if (!run.lookUp("myTrips")) {
            return ToolRun.ENOUGH;
        }
        Optional<JsonNode> mine = guarded.call("rental", () -> rentals.myTrips(run.bearer()));
        if (mine.isEmpty()) {
            return UNREACHABLE;
        }
        List<JsonNode> trips = Json.items(mine.get());
        if (trips.isEmpty()) {
            return "They haven't planned a trip. The trip planner starts at /account/trips/new.";
        }
        List<Card.Link> links = trips.stream().map(t -> new Card.Link(Json.text(t, "title"), Words.joined(
                Json.text(t, "startsOn") + " to " + Json.text(t, "endsOn"), Json.integer(t, "groupSize") + " people",
                t.path("cancelled").asBoolean() ? "cancelled" : tripStatus(t)), "/account/trips/" + Json.text(t, "id"))).toList();
        run.found(new Card.Account("Your trips", links));
        return "Their trips, shown as a list:\n" + links.stream()
                .map(link -> "- " + link.title() + ": " + link.detail() + ", at " + link.href())
                .collect(Collectors.joining("\n"));
    }

    private static String adStatus(JsonNode ad) {
        String status = String.valueOf(Json.text(ad, "status"));
        return switch (status) {
            case "ACTIVE" -> "live";
            case "PENDING_REVIEW", "SUBMITTED" -> "waiting for review";
            case "PAYMENT_REQUIRED" -> "needs an ad slot (free ads for this month are used up)";
            case "REJECTED" -> "turned down" + (Json.text(ad, "rejectionReason") == null ? "" : ": " + Json.text(ad, "rejectionReason"));
            case "DRAFT" -> "a draft, not submitted";
            default -> Words.word(status);
        };
    }

    private static String preorderStatus(JsonNode preorder) {
        String status = String.valueOf(Json.text(preorder, "status"));
        if (!"ACTIVE".equals(status)) {
            return Words.word(status) + (Json.text(preorder, "closedReason") == null ? "" : ": " + Json.text(preorder, "closedReason"));
        }
        Integer index = Json.integer(preorder, "stageIndex");
        Integer count = Json.integer(preorder, "stageCount");
        return "stage " + (index == null ? "?" : index + 1) + " of " + (count == null ? "?" : count) + ": "
               + Json.text(preorder, "stageLabel") + (preorder.path("deposit").isObject() ? ", deposit recorded" : "");
    }

    private static String tripStatus(JsonNode trip) {
        String bus = String.valueOf(Json.text(trip, "busStatus"));
        Integer quotes = Json.integer(trip, "quotes");
        return switch (bus) {
            case "CONFIRMED" -> "bus booked";
            case "QUOTED" -> (quotes == null ? "prices" : quotes + (quotes == 1 ? " price" : " prices")) + " to choose from";
            case "ASKED" -> "waiting for prices";
            default -> "no bus asked yet";
        };
    }

    private static String when(String instant) {
        return instant == null ? null : WHEN.format(Instant.parse(instant));
    }
}
