package io.github.trysac.hex_hotel_reservations.domain;

/**
 * Base error of this library. Every error carries a stable machine-readable code and a message that
 * never contains guest data or more than 200 characters of input.
 */
public abstract class HexHotelException extends RuntimeException {

  private static final long serialVersionUID = 1L;

  private final String code;

  /**
   * Creates a new error.
   *
   * @param code the stable machine-readable error code
   * @param message the human-readable description
   */
  protected HexHotelException(String code, String message) {
    super(message);
    this.code = code;
  }

  /**
   * Returns the stable machine-readable error code.
   *
   * @return the error code
   */
  public String code() {
    return code;
  }
}
