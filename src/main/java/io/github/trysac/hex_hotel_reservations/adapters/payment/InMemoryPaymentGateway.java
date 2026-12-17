package io.github.trysac.hex_hotel_reservations.adapters.payment;

import io.github.trysac.hex_hotel_reservations.application.port.PaymentGateway;
import io.github.trysac.hex_hotel_reservations.domain.Money;
import io.github.trysac.hex_hotel_reservations.domain.NotFoundException;
import io.github.trysac.hex_hotel_reservations.domain.ReservationId;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/** Outbound adapter keeping charges in memory with a bounded store. */
public final class InMemoryPaymentGateway implements PaymentGateway {

  /** Maximum number of outstanding charges; the eldest entry is evicted beyond it. */
  public static final int MAX_CHARGES = 10_000;

  private final Map<String, ReservationId> charges = new LinkedHashMap<>();
  private long counter;

  /** Creates an empty gateway. */
  public InMemoryPaymentGateway() {}

  /**
   * Charges the amount for the reservation.
   *
   * @param reservationId the reservation being paid
   * @param amount the amount to charge
   * @return the id of the created charge
   */
  @Override
  public synchronized String charge(ReservationId reservationId, Money amount) {
    Objects.requireNonNull(reservationId, "reservationId");
    Objects.requireNonNull(amount, "amount");
    if (charges.size() >= MAX_CHARGES) {
      charges.remove(charges.keySet().iterator().next());
    }
    String chargeId = "charge-" + ++counter;
    charges.put(chargeId, reservationId);
    return chargeId;
  }

  /**
   * Refunds a charge.
   *
   * @param chargeId the charge to refund
   * @throws NotFoundException when the charge is unknown
   */
  @Override
  public synchronized void refund(String chargeId) {
    Objects.requireNonNull(chargeId, "chargeId");
    if (charges.remove(chargeId) == null) {
      throw new NotFoundException("charge " + chargeId);
    }
  }

  /**
   * Returns whether the charge is still outstanding.
   *
   * @param chargeId the charge to look up
   * @return true when the charge has not been refunded
   */
  public synchronized boolean hasCharge(String chargeId) {
    Objects.requireNonNull(chargeId, "chargeId");
    return charges.containsKey(chargeId);
  }

  /**
   * Returns the ids of all outstanding charges.
   *
   * @return an unmodifiable copy of the outstanding charge ids
   */
  public synchronized Set<String> outstandingCharges() {
    return Set.copyOf(charges.keySet());
  }
}
