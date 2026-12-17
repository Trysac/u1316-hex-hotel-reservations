package io.github.trysac.hex_hotel_reservations.domain;

/**
 * An immutable amount of money.
 *
 * @param amount the amount in the smallest unit of the currency
 * @param currency the three-letter uppercase currency code
 */
public record Money(long amount, String currency) {

  /** Maximum amount, guarding downstream systems against overflow. */
  public static final long MAX_AMOUNT = 1_000_000_000L;

  /**
   * Creates the amount.
   *
   * @param amount a value between 0 and {@value #MAX_AMOUNT}
   * @param currency a three-letter uppercase currency code
   * @throws IllegalArgumentException when the amount or the currency is invalid
   */
  public Money {
    if (amount < 0 || amount > MAX_AMOUNT) {
      throw new IllegalArgumentException("amount must be between 0 and 1000000000");
    }
    if (currency == null || !currency.matches("[A-Z]{3}")) {
      throw new IllegalArgumentException("currency must be three uppercase letters");
    }
  }
}
