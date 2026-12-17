package io.github.trysac.hex_hotel_reservations.domain;

import java.time.LocalDate;
import java.util.Objects;

/**
 * An immutable date range from check-in (inclusive) to check-out (exclusive).
 *
 * @param checkIn the first night of the stay
 * @param checkOut the morning after the last night of the stay
 */
public record Stay(LocalDate checkIn, LocalDate checkOut) {

  /**
   * Creates the stay.
   *
   * @param checkIn the first night of the stay
   * @param checkOut the morning after the last night, strictly after the check-in
   * @throws NullPointerException when a date is null
   * @throws IllegalArgumentException when the check-out is not after the check-in
   */
  public Stay {
    Objects.requireNonNull(checkIn, "checkIn");
    Objects.requireNonNull(checkOut, "checkOut");
    if (!checkOut.isAfter(checkIn)) {
      throw new IllegalArgumentException("checkOut must be after checkIn");
    }
  }

  /**
   * Returns whether this stay and {@code other} share at least one night. A check-out on the day of
   * the other stay's check-in does not overlap.
   *
   * @param other the stay to compare with
   * @return true when the two stays overlap
   * @throws NullPointerException when {@code other} is null
   */
  public boolean overlaps(Stay other) {
    Objects.requireNonNull(other, "other");
    return checkIn.isBefore(other.checkOut) && other.checkIn.isBefore(checkOut);
  }
}
