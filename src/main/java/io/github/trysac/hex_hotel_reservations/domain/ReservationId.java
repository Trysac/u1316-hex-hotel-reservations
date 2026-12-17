package io.github.trysac.hex_hotel_reservations.domain;

import java.util.UUID;

/**
 * Identifier of a reservation.
 *
 * @param value the underlying identifier string
 */
public record ReservationId(String value) {

  /** Maximum length of the underlying value. */
  public static final int MAX_LENGTH = 64;

  /**
   * Creates the identifier.
   *
   * @param value a non-blank string of at most {@value #MAX_LENGTH} characters
   * @throws IllegalArgumentException when the value is blank or too long
   */
  public ReservationId {
    if (value == null || value.isBlank() || value.length() > MAX_LENGTH) {
      throw new IllegalArgumentException(
          "reservationId must be a non-blank string of at most 64 characters");
    }
  }

  /**
   * Creates a fresh random identifier.
   *
   * @return a new identifier
   */
  public static ReservationId random() {
    return new ReservationId(UUID.randomUUID().toString());
  }

  /**
   * Creates the identifier from {@code value}.
   *
   * @param value a non-blank string of at most {@value #MAX_LENGTH} characters
   * @return the identifier
   * @throws IllegalArgumentException when the value is blank or too long
   */
  public static ReservationId of(String value) {
    return new ReservationId(value);
  }
}
