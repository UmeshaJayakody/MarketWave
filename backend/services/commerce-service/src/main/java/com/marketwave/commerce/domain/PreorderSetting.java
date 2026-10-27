package com.marketwave.commerce.domain;

import com.marketwave.commons.core.error.BadRequestException;
import com.marketwave.commons.core.error.BusinessRuleException;
import com.marketwave.commons.core.text.Slugs;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * How a dealer runs pre-orders for one ad: how many places there are, whether registration
 * is open, a note for buyers, and the stages each registered buyer moves through. An ad with
 * no row yet is open with {@link #DEFAULT_PLACES} places and the {@link #DEFAULT_STAGES}.
 */
@Entity
@Table(name = "preorder_settings")
public class PreorderSetting {

    public static final int DEFAULT_PLACES = 10;
    public static final int MAX_PLACES = 500;
    public static final int MIN_STAGES = 2;
    public static final int MAX_STAGES = 12;
    public static final int MAX_LABEL = 40;

    /** What most imports go through; the dealer renames, adds or removes steps per ad. */
    public static final List<PreorderStage> DEFAULT_STAGES = List.of(
            new PreorderStage("registered", "Registered"),
            new PreorderStage("ordered", "Ordered from the supplier"),
            new PreorderStage("leaving", "Leaving the origin country"),
            new PreorderStage("shipping", "Shipping"),
            new PreorderStage("port", "At the port"),
            new PreorderStage("customs", "Clearing customs"),
            new PreorderStage("ready", "Ready for collection"),
            new PreorderStage("delivered", "Delivered"));

    /** A stage as the dealer sends it: an existing key to keep (and maybe rename), or none for a new stage. */
    public record StageInput(String key, String label) {
    }

    @Id
    @Column(name = "ad_id", nullable = false, updatable = false)
    private UUID adId;

    /** The dealer's switch; registration also stops when every place is taken. */
    @Column(name = "open", nullable = false)
    private boolean open;

    @Column(name = "places", nullable = false)
    private int places;

    @Column(name = "note")
    private String note;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "preorder_stages", joinColumns = @JoinColumn(name = "ad_id"))
    @OrderColumn(name = "position")
    private List<PreorderStage> stages = new ArrayList<>();

    protected PreorderSetting() {
    }

    public PreorderSetting(UUID adId, Instant at) {
        this.adId = adId;
        this.open = true;
        this.places = DEFAULT_PLACES;
        this.updatedAt = at;
    }

    /** The ad's stages, first to last; the defaults until the dealer saves their own. */
    public List<PreorderStage> stages() {
        return stages.isEmpty() ? DEFAULT_STAGES : List.copyOf(stages);
    }

    public PreorderStage firstStage() {
        return stages().getFirst();
    }

    public boolean isLastStage(String key) {
        return stages().getLast().key().equals(key);
    }

    public int indexOf(String key) {
        List<PreorderStage> all = stages();
        for (int i = 0; i < all.size(); i++) {
            if (all.get(i).key().equals(key)) {
                return i;
            }
        }
        return -1;
    }

    public PreorderStage stage(String key) {
        return stages().stream().filter(stage -> stage.key().equals(key)).findFirst()
                .orElseThrow(() -> new BadRequestException("UNKNOWN_STAGE", "This vehicle has no such stage",
                        Map.of("field", "stageKey")));
    }

    /** Whether a buyer can register now, with this many places taken. */
    public boolean takesRegistrations(int registered) {
        return open && registered < places;
    }

    /**
     * The dealer's changes. Places can't drop below the people already registered, and a stage
     * someone is at can't be removed: move them first.
     */
    public void change(int places, boolean open, String note, List<StageInput> input, int registered,
                       Set<String> stagesInUse, Instant at) {
        if (places < 1 || places > MAX_PLACES) {
            throw invalid("places", "Places must be between 1 and " + MAX_PLACES);
        }
        if (places < registered) {
            throw new BusinessRuleException("PLACES_BELOW_REGISTERED",
                    registered + " people are registered, so there must be at least " + registered + " places",
                    Map.of("field", "places"));
        }
        List<PreorderStage> next = input == null ? stages() : stagesFrom(input);
        Set<String> kept = next.stream().map(PreorderStage::key).collect(Collectors.toSet());
        List<String> dropped = stagesInUse.stream().filter(key -> !kept.contains(key)).sorted().toList();
        if (!dropped.isEmpty()) {
            String labels = stages().stream().filter(stage -> dropped.contains(stage.key())).map(PreorderStage::label)
                    .collect(Collectors.joining(", "));
            throw new BusinessRuleException("STAGE_IN_USE",
                    "Some people are at " + labels + ". Move them to another stage before removing it.",
                    Map.of("field", "stages"));
        }
        this.places = places;
        this.open = open;
        this.note = note == null || note.isBlank() ? null : note.strip();
        this.stages = new ArrayList<>(next);
        this.updatedAt = at;
    }

    private List<PreorderStage> stagesFrom(List<StageInput> input) {
        if (input.size() < MIN_STAGES || input.size() > MAX_STAGES) {
            throw invalid("stages", "Use between " + MIN_STAGES + " and " + MAX_STAGES + " stages");
        }
        Set<String> known = stages().stream().map(PreorderStage::key).collect(Collectors.toSet());
        Set<String> used = new HashSet<>();
        List<PreorderStage> result = new ArrayList<>();
        for (StageInput stage : input) {
            String label = stage.label() == null ? "" : stage.label().strip();
            if (label.isEmpty() || label.length() > MAX_LABEL) {
                throw invalid("stages", "Give every stage a name of up to " + MAX_LABEL + " characters");
            }
            String key = stage.key();
            if (key != null && !key.isBlank()) {
                if (!known.contains(key)) {
                    throw invalid("stages", "Unknown stage " + key);
                }
            } else {
                key = newKey(label, known, used);
            }
            if (!used.add(key)) {
                throw invalid("stages", "Each stage can appear only once");
            }
            result.add(new PreorderStage(key, label));
        }
        return result;
    }

    /** A key from the label ("At the port" -> "at-the-port"), unique among the ad's stages. */
    private static String newKey(String label, Set<String> known, Set<String> used) {
        String base = Slugs.slugify(label);
        base = base.isEmpty() ? "stage" : base.length() > 32 ? base.substring(0, 32) : base;
        String key = base;
        for (int n = 2; known.contains(key) || used.contains(key); n++) {
            key = base + "-" + n;
        }
        return key;
    }

    private static BadRequestException invalid(String field, String message) {
        return new BadRequestException("VALIDATION_FAILED", message,
                Map.of("errors", List.of(Map.of("field", field, "message", message))));
    }

    public UUID getAdId() { return adId; }
    public boolean isOpen() { return open; }
    public int getPlaces() { return places; }
    public String getNote() { return note; }
    public Instant getUpdatedAt() { return updatedAt; }
}
