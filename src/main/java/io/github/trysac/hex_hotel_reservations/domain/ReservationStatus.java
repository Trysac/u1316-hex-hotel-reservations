package io.github.trysac.hex_hotel_reservations.domain;

/** Lifecycle states of a reservation. */
public enum ReservationStatus {
  /** Awaiting payment. */
  PENDING,
  /** Payment confirmed and the room is held. */
  CONFIRMED,
  /** The guest arrived. */
  CHECKED_IN,
  /** The guest left. */
  CHECKED_OUT,
  /** The reservation will not happen. */
  CANCELLED
}
