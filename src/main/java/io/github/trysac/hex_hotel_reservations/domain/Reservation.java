package io.github.trysac.hex_hotel_reservations.domain;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * The Reservation aggregate. It moves only PENDING -> CONFIRMED -> CHECKED_IN -> CHECKED_OUT, or
 * PENDING/CONFIRMED -> CANCELLED; every other transition is rejected.
 */
public final class Reservation {

  /** Maximum length of a guest name. */
  public static final int MAX_GUEST_NAME_LENGTH = 100;

  private final ReservationId id;
  private final RoomId roomId;
  private final Stay stay;
  private final String guestName;
  private final ReservationStatus status;
  private final List<DomainEvent> events;

  /**
   * Creates a pending reservation.
   *
   * @param id the reservation id
   * @param roomId the reserved room
   * @param stay the requested stay
   * @param guestName the name of the guest
   * @throws NullPointerException when an argument other than the guest name is null
   * @throws IllegalArgumentException when the guest name is blank or longer than {@value
   *     #MAX_GUEST_NAME_LENGTH} characters
   */
  public Reservation(ReservationId id, RoomId roomId, Stay stay, String guestName) {
    this(id, roomId, stay, guestName, ReservationStatus.PENDING, List.of());
  }

  /**
   * Rehydrates a reservation with the given status; used by persistence adapters.
   *
   * @param id the reservation id
   * @param roomId the reserved room
   * @param stay the reserved stay
   * @param guestName the name of the guest
   * @param status the stored status
   * @return the rehydrated reservation
   * @throws NullPointerException when an argument is null
   * @throws IllegalArgumentException when the guest name is invalid
   */
  public static Reservation restore(
      ReservationId id, RoomId roomId, Stay stay, String guestName, ReservationStatus status) {
    return new Reservation(id, roomId, stay, guestName, status, List.of());
  }

  private Reservation(
      ReservationId id,
      RoomId roomId,
      Stay stay,
      String guestName,
      ReservationStatus status,
      List<DomainEvent> events) {
    this.id = Objects.requireNonNull(id, "id");
    this.roomId = Objects.requireNonNull(roomId, "roomId");
    this.stay = Objects.requireNonNull(stay, "stay");
    if (guestName == null
        || guestName.strip().isEmpty()
        || guestName.strip().length() > MAX_GUEST_NAME_LENGTH) {
      throw new IllegalArgumentException(
          "guestName must be a non-blank string of at most 100 characters");
    }
    this.guestName = guestName.strip();
    this.status = Objects.requireNonNull(status, "status");
    this.events = List.copyOf(events);
  }

  /**
   * Returns the reservation id.
   *
   * @return the id
   */
  public ReservationId id() {
    return id;
  }

  /**
   * Returns the reserved room.
   *
   * @return the room id
   */
  public RoomId roomId() {
    return roomId;
  }

  /**
   * Returns the reserved stay.
   *
   * @return the stay
   */
  public Stay stay() {
    return stay;
  }

  /**
   * Returns the name of the guest.
   *
   * @return the trimmed guest name
   */
  public String guestName() {
    return guestName;
  }

  /**
   * Returns the lifecycle state.
   *
   * @return the status
   */
  public ReservationStatus status() {
    return status;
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
   * Confirms the reservation: PENDING -> CONFIRMED.
   *
   * @return the confirmed reservation
   * @throws IllegalReservationTransitionException from any other state
   */
  public Reservation confirm() {
    return moveTo(
        ReservationStatus.CONFIRMED,
        EnumSet.of(ReservationStatus.PENDING),
        new DomainEvent.ReservationConfirmed(id));
  }

  /**
   * Checks the guest in: CONFIRMED -> CHECKED_IN.
   *
   * @return the checked-in reservation
   * @throws IllegalReservationTransitionException from any other state
   */
  public Reservation checkIn() {
    return moveTo(ReservationStatus.CHECKED_IN, EnumSet.of(ReservationStatus.CONFIRMED), null);
  }

  /**
   * Checks the guest out: CHECKED_IN -> CHECKED_OUT.
   *
   * @return the checked-out reservation
   * @throws IllegalReservationTransitionException from any other state
   */
  public Reservation checkOut() {
    return moveTo(ReservationStatus.CHECKED_OUT, EnumSet.of(ReservationStatus.CHECKED_IN), null);
  }

  /**
   * Cancels the reservation: PENDING or CONFIRMED -> CANCELLED.
   *
   * @return the cancelled reservation
   * @throws IllegalReservationTransitionException from any other state
   */
  public Reservation cancel() {
    return moveTo(
        ReservationStatus.CANCELLED,
        EnumSet.of(ReservationStatus.PENDING, ReservationStatus.CONFIRMED),
        new DomainEvent.ReservationCancelled(id));
  }

  private Reservation moveTo(
      ReservationStatus next, Set<ReservationStatus> allowed, DomainEvent event) {
    if (!allowed.contains(status)) {
      throw new IllegalReservationTransitionException(
          "cannot move reservation from " + status + " to " + next);
    }
    List<DomainEvent> nextEvents = event == null ? events : append(events, event);
    return new Reservation(id, roomId, stay, guestName, next, nextEvents);
  }

  private static <T> List<T> append(List<T> list, T value) {
    List<T> next = new ArrayList<>(list);
    next.add(value);
    return List.copyOf(next);
  }
}
