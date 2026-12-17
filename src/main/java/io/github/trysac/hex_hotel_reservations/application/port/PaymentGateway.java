package io.github.trysac.hex_hotel_reservations.application.port;

import io.github.trysac.hex_hotel_reservations.domain.Money;
import io.github.trysac.hex_hotel_reservations.domain.PaymentFailedException;
import io.github.trysac.hex_hotel_reservations.domain.ReservationId;

/** Outbound port charging payments. */
public interface PaymentGateway {

  /**
   * Charges the amount for the reservation.
   *
   * @param reservationId the reservation being paid
   * @param amount the amount to charge
   * @return the id of the created charge
   * @throws PaymentFailedException when the charge fails
   */
  String charge(ReservationId reservationId, Money amount);

  /**
   * Refunds a charge.
   *
   * @param chargeId the charge to refund
   */
  void refund(String chargeId);
}
