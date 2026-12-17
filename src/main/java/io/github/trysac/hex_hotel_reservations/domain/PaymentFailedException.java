package io.github.trysac.hex_hotel_reservations.domain;

/** Thrown by the payment port when a charge cannot be completed. */
public final class PaymentFailedException extends HexHotelException {

  private static final long serialVersionUID = 1L;

  /**
   * Creates the error.
   *
   * @param message a short description of the failure
   */
  public PaymentFailedException(String message) {
    super("PAYMENT_FAILED", message);
  }
}
