package io.github.trysac.hex_hotel_reservations.domain;

/** Thrown when a reservation moves between states outside its lifecycle. */
public final class IllegalReservationTransitionException extends HexHotelException {

  private static final long serialVersionUID = 1L;

  /**
   * Creates the error.
   *
   * @param message a description of the rejected transition
   */
  public IllegalReservationTransitionException(String message) {
    super("ILLEGAL_RESERVATION_TRANSITION", message);
  }
}
