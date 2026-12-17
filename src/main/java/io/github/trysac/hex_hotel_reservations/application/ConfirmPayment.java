package io.github.trysac.hex_hotel_reservations.application;

import io.github.trysac.hex_hotel_reservations.application.port.ReservationRepository;
import io.github.trysac.hex_hotel_reservations.domain.Money;
import io.github.trysac.hex_hotel_reservations.domain.NotFoundException;
import io.github.trysac.hex_hotel_reservations.domain.Reservation;
import io.github.trysac.hex_hotel_reservations.domain.ReservationId;
import java.util.Objects;

/** Use case running the payment saga of a pending reservation. */
public final class ConfirmPayment {

  /**
   * Command of this use case.
   *
   * @param reservationId the id of the pending reservation
   * @param amount the amount to charge
   */
  public record Command(ReservationId reservationId, Money amount) {}

  private final ReservationRepository reservations;
  private final PaymentSaga saga;

  /**
   * Creates the use case.
   *
   * @param reservations the outbound port storing reservations
   * @param saga the payment saga to run
   */
  public ConfirmPayment(ReservationRepository reservations, PaymentSaga saga) {
    this.reservations = Objects.requireNonNull(reservations, "reservations");
    this.saga = Objects.requireNonNull(saga, "saga");
  }

  /**
   * Runs the payment saga for the reservation.
   *
   * @param command the command to execute
   * @return the result of the saga, never null
   * @throws NotFoundException when the reservation is unknown
   */
  public PaymentSaga.Result handle(Command command) {
    Objects.requireNonNull(command, "command");
    Reservation reservation =
        reservations
            .findById(command.reservationId())
            .orElseThrow(
                () -> new NotFoundException("reservation " + command.reservationId().value()));
    return saga.run(reservation, command.amount());
  }
}
