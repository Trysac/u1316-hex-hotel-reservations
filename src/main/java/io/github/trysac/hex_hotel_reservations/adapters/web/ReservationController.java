package io.github.trysac.hex_hotel_reservations.adapters.web;

import io.github.trysac.hex_hotel_reservations.application.CancelReservation;
import io.github.trysac.hex_hotel_reservations.application.ConfirmPayment;
import io.github.trysac.hex_hotel_reservations.application.GetReservation;
import io.github.trysac.hex_hotel_reservations.application.PaymentSaga;
import io.github.trysac.hex_hotel_reservations.application.ReserveRoom;
import io.github.trysac.hex_hotel_reservations.domain.Money;
import io.github.trysac.hex_hotel_reservations.domain.NotFoundException;
import io.github.trysac.hex_hotel_reservations.domain.OverlappingStayException;
import io.github.trysac.hex_hotel_reservations.domain.Reservation;
import io.github.trysac.hex_hotel_reservations.domain.ReservationId;
import io.github.trysac.hex_hotel_reservations.domain.RoomId;
import io.github.trysac.hex_hotel_reservations.domain.Stay;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Objects;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Inbound REST adapter exposing the reservation use cases under {@code /reservations}. */
@RestController
@RequestMapping("/reservations")
public final class ReservationController {

  /**
   * Body of {@code POST /reservations}.
   *
   * @param roomId the room to reserve
   * @param checkIn the first night, an ISO-8601 date
   * @param checkOut the morning after the last night, an ISO-8601 date
   * @param guestName the name of the guest
   */
  public record CreateReservationRequest(
      String roomId, String checkIn, String checkOut, String guestName) {}

  /**
   * Body of {@code POST /reservations/{id}/payment}.
   *
   * @param amount the amount to charge in the smallest unit of the currency
   * @param currency a three-letter uppercase currency code
   */
  public record PaymentRequest(long amount, String currency) {}

  /**
   * Response body describing a reservation.
   *
   * @param id the reservation id
   * @param roomId the reserved room
   * @param checkIn the first night
   * @param checkOut the morning after the last night
   * @param guestName the name of the guest
   * @param status the lifecycle state
   */
  public record ReservationResponse(
      String id, String roomId, String checkIn, String checkOut, String guestName, String status) {}

  /**
   * Response body of the payment endpoint.
   *
   * @param reservationId the reservation that was paid
   * @param outcome the saga outcome, COMPLETED or COMPENSATED
   */
  public record PaymentResponse(String reservationId, String outcome) {}

  /**
   * Error body with a stable machine-readable code.
   *
   * @param code the machine-readable error code
   * @param message the human-readable description
   */
  public record ErrorResponse(String code, String message) {}

  private final ReserveRoom reserveRoom;
  private final CancelReservation cancelReservation;
  private final ConfirmPayment confirmPayment;
  private final GetReservation getReservation;

  /**
   * Creates the controller.
   *
   * @param reserveRoom the use case creating reservations
   * @param cancelReservation the use case cancelling reservations
   * @param confirmPayment the use case running the payment saga
   * @param getReservation the use case reading reservations
   */
  public ReservationController(
      ReserveRoom reserveRoom,
      CancelReservation cancelReservation,
      ConfirmPayment confirmPayment,
      GetReservation getReservation) {
    this.reserveRoom = Objects.requireNonNull(reserveRoom, "reserveRoom");
    this.cancelReservation = Objects.requireNonNull(cancelReservation, "cancelReservation");
    this.confirmPayment = Objects.requireNonNull(confirmPayment, "confirmPayment");
    this.getReservation = Objects.requireNonNull(getReservation, "getReservation");
  }

  /**
   * Creates a pending reservation.
   *
   * @param request the reservation body
   * @return 201 with the reservation, 409 on an overlapping stay, 404 on an unknown room, 400 on
   *     invalid input
   */
  @PostMapping
  public ResponseEntity<Object> create(@RequestBody CreateReservationRequest request) {
    Objects.requireNonNull(request, "request");
    try {
      Reservation reservation =
          reserveRoom.handle(
              new ReserveRoom.Command(
                  RoomId.of(request.roomId()),
                  new Stay(parseDate(request.checkIn()), parseDate(request.checkOut())),
                  request.guestName()));
      return ResponseEntity.status(HttpStatus.CREATED).body(toResponse(reservation));
    } catch (OverlappingStayException e) {
      return ResponseEntity.status(HttpStatus.CONFLICT)
          .body(new ErrorResponse(e.code(), e.getMessage()));
    } catch (NotFoundException e) {
      return notFound(e);
    } catch (IllegalArgumentException e) {
      return badRequest(e);
    }
  }

  /**
   * Runs the payment saga of a reservation.
   *
   * @param id the reservation id
   * @param request the payment body
   * @return 200 with the saga outcome, 404 when unknown, 400 on invalid input
   */
  @PostMapping("/{id}/payment")
  public ResponseEntity<Object> pay(@PathVariable String id, @RequestBody PaymentRequest request) {
    Objects.requireNonNull(request, "request");
    try {
      PaymentSaga.Result result =
          confirmPayment.handle(
              new ConfirmPayment.Command(
                  ReservationId.of(id), new Money(request.amount(), request.currency())));
      return ResponseEntity.ok(new PaymentResponse(id, result.outcome().name()));
    } catch (NotFoundException e) {
      return notFound(e);
    } catch (IllegalArgumentException e) {
      return badRequest(e);
    }
  }

  /**
   * Cancels a reservation.
   *
   * @param id the reservation id
   * @return 200 with the cancelled reservation, 404 when unknown, 400 on a malformed id
   */
  @PostMapping("/{id}/cancel")
  public ResponseEntity<Object> cancel(@PathVariable String id) {
    try {
      return ResponseEntity.ok(toResponse(cancelReservation.handle(ReservationId.of(id))));
    } catch (NotFoundException e) {
      return notFound(e);
    } catch (IllegalArgumentException e) {
      return badRequest(e);
    }
  }

  /**
   * Returns a reservation.
   *
   * @param id the reservation id
   * @return 200 with the reservation, 404 when unknown, 400 on a malformed id
   */
  @GetMapping("/{id}")
  public ResponseEntity<Object> get(@PathVariable String id) {
    try {
      return ResponseEntity.ok(toResponse(getReservation.handle(ReservationId.of(id))));
    } catch (NotFoundException e) {
      return notFound(e);
    } catch (IllegalArgumentException e) {
      return badRequest(e);
    }
  }

  private static ReservationResponse toResponse(Reservation reservation) {
    return new ReservationResponse(
        reservation.id().value(),
        reservation.roomId().value(),
        reservation.stay().checkIn().toString(),
        reservation.stay().checkOut().toString(),
        reservation.guestName(),
        reservation.status().name());
  }

  private static LocalDate parseDate(String value) {
    if (value == null || value.isBlank()) {
      throw new IllegalArgumentException("date is required");
    }
    try {
      return LocalDate.parse(value);
    } catch (DateTimeParseException e) {
      throw new IllegalArgumentException(
          "invalid date: " + value.substring(0, Math.min(value.length(), 30)), e);
    }
  }

  private static ResponseEntity<Object> notFound(NotFoundException e) {
    return ResponseEntity.status(HttpStatus.NOT_FOUND)
        .body(new ErrorResponse(e.code(), e.getMessage()));
  }

  private static ResponseEntity<Object> badRequest(IllegalArgumentException e) {
    return ResponseEntity.status(HttpStatus.BAD_REQUEST)
        .body(new ErrorResponse("INVALID_REQUEST", e.getMessage()));
  }
}
