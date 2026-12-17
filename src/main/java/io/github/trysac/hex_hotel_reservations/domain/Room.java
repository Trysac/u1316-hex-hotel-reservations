package io.github.trysac.hex_hotel_reservations.domain;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** The Room aggregate: it owns the stays that block it and enforces availability itself. */
public final class Room {

  private final RoomId id;
  private final List<Stay> holds;
  private final List<DomainEvent> events;

  /**
   * Creates a room without holds.
   *
   * @param id the room id
   * @throws NullPointerException when {@code id} is null
   */
  public Room(RoomId id) {
    this(id, List.of(), List.of());
  }

  private Room(RoomId id, List<Stay> holds, List<DomainEvent> events) {
    this.id = Objects.requireNonNull(id, "id");
    this.holds = List.copyOf(holds);
    this.events = List.copyOf(events);
  }

  /**
   * Returns the room id.
   *
   * @return the id
   */
  public RoomId id() {
    return id;
  }

  /**
   * Returns the stays currently blocking the room.
   *
   * @return an unmodifiable list of holds
   */
  public List<Stay> holds() {
    return holds;
  }

  /**
   * Returns the domain events raised so far.
   *
   * @return an unmodifiable list of events
   */
  public List<DomainEvent> events() {
    return events;
  }

  /**
   * Returns whether the stay could be booked.
   *
   * @param stay the requested stay
   * @return true when no hold overlaps the stay
   * @throws NullPointerException when {@code stay} is null
   */
  public boolean isAvailable(Stay stay) {
    Objects.requireNonNull(stay, "stay");
    return holds.stream().noneMatch(stay::overlaps);
  }

  /**
   * Books the stay, blocking the room for its nights.
   *
   * @param stay the stay to book
   * @return the room with the new hold
   * @throws OverlappingStayException when the stay overlaps an existing hold
   * @throws NullPointerException when {@code stay} is null
   */
  public Room book(Stay stay) {
    Objects.requireNonNull(stay, "stay");
    if (!isAvailable(stay)) {
      throw new OverlappingStayException("stay overlaps an existing hold");
    }
    return new Room(id, append(holds, stay), append(events, new DomainEvent.RoomHeld(id, stay)));
  }

  /**
   * Releases the hold blocking the stay; a no-op when the room is not held for it.
   *
   * @param stay the stay to release
   * @return the room without the hold
   * @throws NullPointerException when {@code stay} is null
   */
  public Room release(Stay stay) {
    Objects.requireNonNull(stay, "stay");
    List<Stay> next = new ArrayList<>(holds);
    if (!next.remove(stay)) {
      return this;
    }
    return new Room(id, List.copyOf(next), append(events, new DomainEvent.RoomReleased(id, stay)));
  }

  private static <T> List<T> append(List<T> list, T value) {
    List<T> next = new ArrayList<>(list);
    next.add(value);
    return List.copyOf(next);
  }
}
