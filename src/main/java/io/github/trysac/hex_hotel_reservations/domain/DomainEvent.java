package io.github.trysac.hex_hotel_reservations.domain;

/** Domain events raised by the aggregates; a sealed interface of immutable records. */
public sealed interface DomainEvent {

  /**
   * The room was held for a stay.
   *
   * @param roomId the room that was held
   * @param stay the stay that now blocks the room
   */
  record RoomHeld(RoomId roomId, Stay stay) implements DomainEvent {}

  /**
   * A hold on the room was released.
   *
   * @param roomId the room that was released
   * @param stay the stay that stopped blocking the room
   */
  record RoomReleased(RoomId roomId, Stay stay) implements DomainEvent {}

  /**
   * The reservation was confirmed.
   *
   * @param reservationId the reservation that was confirmed
   */
  record ReservationConfirmed(ReservationId reservationId) implements DomainEvent {}

  /**
   * The reservation was cancelled.
   *
   * @param reservationId the reservation that was cancelled
   */
  record ReservationCancelled(ReservationId reservationId) implements DomainEvent {}
}
