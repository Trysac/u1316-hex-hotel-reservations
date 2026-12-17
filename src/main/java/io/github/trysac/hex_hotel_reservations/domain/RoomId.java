package io.github.trysac.hex_hotel_reservations.domain;

/**
 * Identifier of a room.
 *
 * @param value the underlying identifier string
 */
public record RoomId(String value) {

  /** Maximum length of the underlying value. */
  public static final int MAX_LENGTH = 64;

  /**
   * Creates the identifier.
   *
   * @param value a non-blank string of at most {@value #MAX_LENGTH} characters
   * @throws IllegalArgumentException when the value is blank or too long
   */
  public RoomId {
    if (value == null || value.isBlank() || value.length() > MAX_LENGTH) {
      throw new IllegalArgumentException(
          "roomId must be a non-blank string of at most 64 characters");
    }
  }

  /**
   * Creates the identifier from {@code value}.
   *
   * @param value a non-blank string of at most {@value #MAX_LENGTH} characters
   * @return the identifier
   * @throws IllegalArgumentException when the value is blank or too long
   */
  public static RoomId of(String value) {
    return new RoomId(value);
  }
}
