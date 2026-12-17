package io.github.trysac.hex_hotel_reservations.application;

import io.github.trysac.hex_hotel_reservations.application.port.PaymentGateway;
import io.github.trysac.hex_hotel_reservations.application.port.ReservationRepository;
import io.github.trysac.hex_hotel_reservations.application.port.RoomRepository;
import io.github.trysac.hex_hotel_reservations.domain.Money;
import io.github.trysac.hex_hotel_reservations.domain.NotFoundException;
import io.github.trysac.hex_hotel_reservations.domain.Reservation;
import io.github.trysac.hex_hotel_reservations.domain.ReservationStatus;
import io.github.trysac.hex_hotel_reservations.domain.Room;
import java.util.Objects;

/**
 * The payment saga: hold room, charge, confirm. A failure at any step compensates every earlier
 * step, so a run always ends COMPLETED or COMPENSATED with no held room and no charge left.
 */
public final class PaymentSaga {

  /** Steps of the saga, in execution order. */
  public enum Step {
    /** Holds the room for the stay. */
    HOLD_ROOM,
    /** Charges the payment gateway. */
    CHARGE,
    /** Confirms the reservation. */
    CONFIRM
  }

  /** Final state of a saga run. */
  public enum Outcome {
    /** Every step succeeded. */
    COMPLETED,
    /** A step failed and every earlier step was compensated. */
    COMPENSATED
  }

  /**
   * Outcome of a saga run.
   *
   * @param outcome whether the saga completed or compensated
   * @param failedStep the step that failed, null on completion
   * @param chargeId the charge id, null when the saga compensated
   * @param failureMessage the message of the failure, null on completion
   */
  public record Result(Outcome outcome, Step failedStep, String chargeId, String failureMessage) {}

  private final RoomRepository rooms;
  private final ReservationRepository reservations;
  private final PaymentGateway gateway;

  /**
   * Creates the saga.
   *
   * @param rooms the outbound port storing rooms
   * @param reservations the outbound port storing reservations
   * @param gateway the outbound port charging payments
   */
  public PaymentSaga(
      RoomRepository rooms, ReservationRepository reservations, PaymentGateway gateway) {
    this.rooms = Objects.requireNonNull(rooms, "rooms");
    this.reservations = Objects.requireNonNull(reservations, "reservations");
    this.gateway = Objects.requireNonNull(gateway, "gateway");
  }

  /**
   * Runs the saga for the pending reservation.
   *
   * @param reservation the pending reservation to pay
   * @param amount the amount to charge
   * @return COMPLETED when every step succeeded, otherwise COMPENSATED
   * @throws IllegalArgumentException when the reservation is not pending
   */
  public Result run(Reservation reservation, Money amount) {
    Objects.requireNonNull(reservation, "reservation");
    Objects.requireNonNull(amount, "amount");
    if (reservation.status() != ReservationStatus.PENDING) {
      throw new IllegalArgumentException("only pending reservations can be paid");
    }
    Step current = Step.HOLD_ROOM;
    String chargeId = null;
    try {
      Room room =
          rooms
              .findById(reservation.roomId())
              .orElseThrow(() -> new NotFoundException("room " + reservation.roomId().value()));
      rooms.save(room.book(reservation.stay()));
      current = Step.CHARGE;
      chargeId = gateway.charge(reservation.id(), amount);
      current = Step.CONFIRM;
      reservations.save(reservation.confirm());
      return new Result(Outcome.COMPLETED, null, chargeId, null);
    } catch (RuntimeException failure) {
      compensate(reservation, current, chargeId);
      return new Result(Outcome.COMPENSATED, current, null, failure.getMessage());
    }
  }

  private void compensate(Reservation reservation, Step failedStep, String chargeId) {
    if (chargeId != null) {
      gateway.refund(chargeId);
    }
    if (failedStep != Step.HOLD_ROOM) {
      rooms
          .findById(reservation.roomId())
          .ifPresent(room -> rooms.save(room.release(reservation.stay())));
    }
    reservations.save(reservation.cancel());
  }
}
