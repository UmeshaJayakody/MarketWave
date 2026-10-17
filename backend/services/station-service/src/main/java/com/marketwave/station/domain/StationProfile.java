package com.marketwave.station.domain;

import com.marketwave.commons.core.error.BadRequestException;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Everything an owner fills in about a station, checked as a whole: every problem is reported
 * at once, with the field it's in, so the form can point at each.
 *
 * @param bays         how many cars it takes at once: accepted bookings at one time never exceed it
 * @param slotMinutes  booking times come every 30 or 60 minutes
 */
public record StationProfile(String name, String description, Set<StationType> types, String phone, String whatsapp,
                             String address, String city, double latitude, double longitude, String logoUrl,
                             String coverUrl, List<String> photos, List<Service> services, List<ChargerSpec> chargers,
                             List<Hours> hours, int bays, boolean bookingsOpen, int slotMinutes) {

    public static final int MAX_PHOTOS = 12;
    public static final int MAX_SERVICES = 40;
    public static final int MAX_CHARGERS = 20;
    private static final Pattern PHONE = Pattern.compile("^[+0-9 ()-]{7,30}$");
    private static final Pattern URL = Pattern.compile("^https?://\\S{1,490}$");
    private static final BigDecimal MAX_PRICE = new BigDecimal("10000000");
    private static final BigDecimal MAX_POWER = new BigDecimal("400");

    /** @param key null for a new service; an existing one's key keeps bookings pointing at it */
    public record Service(String key, String name, String description, BigDecimal price, Integer minutes) {
    }

    public record ChargerSpec(Connector connector, BigDecimal powerKw, int howMany) {
    }

    public record Hours(DayOfWeek day, LocalTime opens, LocalTime closes) {
    }

    public StationProfile {
        types = types == null ? Set.of() : Set.copyOf(types);
        photos = photos == null ? List.of() : List.copyOf(photos);
        services = services == null ? List.of() : List.copyOf(services);
        chargers = chargers == null ? List.of() : List.copyOf(chargers);
        hours = hours == null ? List.of() : List.copyOf(hours);
    }

    /** @throws BadRequestException INVALID_STATION, listing every problem */
    public StationProfile validated() {
        List<String> problems = new ArrayList<>();
        check(problems, text(name).length() >= 2 && text(name).length() <= 80, "name: 2 to 80 characters");
        check(problems, text(description).length() <= 2000, "description: at most 2000 characters");
        check(problems, !types.isEmpty(), "types: choose at least one of service, wash or charging");
        check(problems, phone != null && PHONE.matcher(phone.strip()).matches() && digits(phone) >= 7,
                "phone: a number customers can call");
        check(problems, blank(whatsapp) || (PHONE.matcher(whatsapp.strip()).matches() && digits(whatsapp) >= 7),
                "whatsapp: a WhatsApp number, or leave it empty");
        check(problems, text(address).length() >= 3 && text(address).length() <= 200, "address: 3 to 200 characters");
        check(problems, text(city).length() >= 2 && text(city).length() <= 80, "city: 2 to 80 characters");
        check(problems, latitude >= 5.8 && latitude <= 9.9 && longitude >= 79.5 && longitude <= 82.0,
                "location: put the pin on the station, in Sri Lanka");
        check(problems, blank(logoUrl) || URL.matcher(logoUrl).matches(), "logoUrl: an uploaded image");
        check(problems, blank(coverUrl) || URL.matcher(coverUrl).matches(), "coverUrl: an uploaded image");
        check(problems, photos.size() <= MAX_PHOTOS, "photos: at most " + MAX_PHOTOS);
        check(problems, photos.stream().allMatch(url -> url != null && URL.matcher(url).matches()), "photos: uploaded images only");
        check(problems, services.size() <= MAX_SERVICES, "services: at most " + MAX_SERVICES);
        for (int i = 0; i < services.size(); i++) {
            Service service = services.get(i);
            check(problems, text(service.name()).length() >= 1 && text(service.name()).length() <= 80,
                    "services[" + i + "].name: 1 to 80 characters");
            check(problems, text(service.description()).length() <= 300, "services[" + i + "].description: at most 300 characters");
            check(problems, service.price() == null || (service.price().signum() >= 0 && service.price().compareTo(MAX_PRICE) <= 0),
                    "services[" + i + "].price: from 0 to 10,000,000, or empty for ask");
            check(problems, service.minutes() == null || (service.minutes() >= 5 && service.minutes() <= 600),
                    "services[" + i + "].minutes: 5 to 600, or empty");
        }
        boolean charging = types.contains(StationType.CHARGING);
        check(problems, !charging || !chargers.isEmpty(), "chargers: list the chargers of a charging station");
        check(problems, chargers.size() <= MAX_CHARGERS, "chargers: at most " + MAX_CHARGERS);
        for (int i = 0; i < chargers.size(); i++) {
            ChargerSpec charger = chargers.get(i);
            check(problems, charger.connector() != null, "chargers[" + i + "].connector: choose the plug");
            check(problems, charger.powerKw() != null && charger.powerKw().compareTo(BigDecimal.ONE) >= 0
                    && charger.powerKw().compareTo(MAX_POWER) <= 0, "chargers[" + i + "].powerKw: 1 to 400 kW");
            check(problems, charger.howMany() >= 1 && charger.howMany() <= 50, "chargers[" + i + "].howMany: 1 to 50");
        }
        Set<DayOfWeek> days = new HashSet<>();
        for (int i = 0; i < hours.size(); i++) {
            Hours day = hours.get(i);
            check(problems, day.day() != null && days.add(day.day()), "hours[" + i + "].day: each day once");
            check(problems, day.opens() != null && day.closes() != null && day.opens().isBefore(day.closes()),
                    "hours[" + i + "]: opens before it closes");
        }
        check(problems, bays >= 1 && bays <= 20, "bays: 1 to 20 cars at once");
        check(problems, slotMinutes == 30 || slotMinutes == 60, "slotMinutes: 30 or 60");
        if (!problems.isEmpty()) {
            throw new BadRequestException("INVALID_STATION",
                    problems.size() == 1 ? "Check the station: " + problems.getFirst() : "The station has " + problems.size() + " problems",
                    Map.of("violations", problems));
        }
        return this;
    }

    /** The types without the chargers of a station that no longer charges. */
    public List<ChargerSpec> chargersToKeep() {
        return types.contains(StationType.CHARGING) ? chargers : List.of();
    }

    public Set<StationType> typeSet() {
        return types.isEmpty() ? EnumSet.noneOf(StationType.class) : EnumSet.copyOf(types);
    }

    private static void check(List<String> problems, boolean ok, String problem) {
        if (!ok) {
            problems.add(problem);
        }
    }

    private static String text(String value) {
        return value == null ? "" : value.strip();
    }

    private static boolean blank(String value) {
        return value == null || value.isBlank();
    }

    private static long digits(String value) {
        return value.chars().filter(Character::isDigit).count();
    }
}
