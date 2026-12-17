package io.github.trysac.hex_hotel_reservations.domain;

/** Thrown when a stay overlaps a hold or reservation that already covers the room. */
public final class OverlappingStayException extends HexHotelException {

  private static final long serialVersionUID = 1L;

  /**
   * Creates the error.
   *
   * @param message a short description of the overlap, without guest data
   */
  public OverlappingStayException(String message) {
    super("OVERLAPPING_STAY", message);
  }
}
