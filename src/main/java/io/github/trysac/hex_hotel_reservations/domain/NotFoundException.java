package io.github.trysac.hex_hotel_reservations.domain;

/** Thrown when an aggregate the caller asked for does not exist. */
public final class NotFoundException extends HexHotelException {

  private static final long serialVersionUID = 1L;

  /**
   * Creates the error.
   *
   * @param what a short description of the missing aggregate, without guest data
   */
  public NotFoundException(String what) {
    super("NOT_FOUND", what + " not found");
  }
}
