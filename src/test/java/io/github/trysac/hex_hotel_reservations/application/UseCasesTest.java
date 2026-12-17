package io.github.trysac.hex_hotel_reservations.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.trysac.hex_hotel_reservations.application.TestDoubles.FakePaymentGateway;
import io.github.trysac.hex_hotel_reservations.application.TestDoubles.FakeReservationRepository;
import io.github.trysac.hex_hotel_reservations.application.TestDoubles.FakeRoomRepository;
import io.github.trysac.hex_hotel_reservations.domain.Money;
import io.github.trysac.hex_hotel_reservations.domain.NotFoundException;
import io.github.trysac.hex_hotel_reservations.domain.OverlappingStayException;
import io.github.trysac.hex_hotel_reservations.domain.Reservation;
import io.github.trysac.hex_hotel_reservations.domain.ReservationId;
import io.github.trysac.hex_hotel_reservations.domain.ReservationStatus;
import io.github.trysac.hex_hotel_reservations.domain.Room;
import io.github.trysac.hex_hotel_reservations.domain.RoomId;
import io.github.trysac.hex_hotel_reservations.domain.Stay;
import java.time.LocalDate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Use case tests with hand-written fakes of the ports; no Spring, no container. */
class UseCasesTest {

  private static final RoomId ROOM = RoomId.of("room-1");
  private static final Stay STAY =
      new Stay(LocalDate.parse("2027-03-01"), LocalDate.parse("2027-03-03"));

  private final FakeRoomRepository rooms = new FakeRoomRepository();
  private final FakeReservationRepository reservations = new FakeReservationRepository();
  private final FakePaymentGateway gateway = new FakePaymentGateway();
  private final ReserveRoom reserveRoom = new ReserveRoom(rooms, reservations);
  private final CancelReservation cancelReservation = new CancelReservation(rooms, reservations);
  private final ConfirmPayment confirmPayment =
      new ConfirmPayment(reservations, new PaymentSaga(rooms, reservations, gateway));

  @BeforeEach
  void seedRoom() {
    rooms.save(new Room(ROOM));
  }

  @Test
  void reservesARoom() {
    Reservation reservation =
        reserveRoom.handle(new ReserveRoom.Command(ROOM, STAY, "Ada Lovelace"));
    assertEquals(ReservationStatus.PENDING, reservation.status());
    assertTrue(reservations.findById(reservation.id()).isPresent());
  }

  @Test
  void rejectsAnOverlappingStay() {
    reserveRoom.handle(new ReserveRoom.Command(ROOM, STAY, "Ada Lovelace"));
    OverlappingStayException error =
        assertThrows(
            OverlappingStayException.class,
            () ->
                reserveRoom.handle(
                    new ReserveRoom.Command(
                        ROOM,
                        new Stay(LocalDate.parse("2027-03-02"), LocalDate.parse("2027-03-04")),
                        "Grace Hopper")));
    assertEquals("OVERLAPPING_STAY", error.code());
  }

  @Test
  void allowsCheckInOnTheDayOfACheckOut() {
    reserveRoom.handle(new ReserveRoom.Command(ROOM, STAY, "Ada Lovelace"));
    Reservation next =
        reserveRoom.handle(
            new ReserveRoom.Command(
                ROOM,
                new Stay(LocalDate.parse("2027-03-03"), LocalDate.parse("2027-03-05")),
                "Grace Hopper"));
    assertEquals(ReservationStatus.PENDING, next.status());
  }

  @Test
  void rejectsAnUnknownRoom() {
    NotFoundException error =
        assertThrows(
            NotFoundException.class,
            () ->
                reserveRoom.handle(
                    new ReserveRoom.Command(RoomId.of("room-9"), STAY, "Ada Lovelace")));
    assertEquals("NOT_FOUND", error.code());
  }

  @Test
  void cancelsAReservation() {
    Reservation reservation =
        reserveRoom.handle(new ReserveRoom.Command(ROOM, STAY, "Ada Lovelace"));
    Reservation cancelled = cancelReservation.handle(reservation.id());
    assertEquals(ReservationStatus.CANCELLED, cancelled.status());
    assertTrue(reservations.findOverlapping(ROOM, STAY).isEmpty());
  }

  @Test
  void cancellingAnUnknownReservationThrows() {
    NotFoundException error =
        assertThrows(
            NotFoundException.class, () -> cancelReservation.handle(ReservationId.of("res-404")));
    assertEquals("NOT_FOUND", error.code());
  }

  @Test
  void cancellingAfterConfirmationReleasesTheHold() {
    Reservation reservation =
        reserveRoom.handle(new ReserveRoom.Command(ROOM, STAY, "Ada Lovelace"));
    confirmPayment.handle(new ConfirmPayment.Command(reservation.id(), new Money(12000, "EUR")));
    assertFalse(rooms.findById(ROOM).orElseThrow().holds().isEmpty());
    cancelReservation.handle(reservation.id());
    assertTrue(rooms.findById(ROOM).orElseThrow().holds().isEmpty());
  }

  @Test
  void confirmsAPayment() {
    Reservation reservation =
        reserveRoom.handle(new ReserveRoom.Command(ROOM, STAY, "Ada Lovelace"));
    PaymentSaga.Result result =
        confirmPayment.handle(
            new ConfirmPayment.Command(reservation.id(), new Money(12000, "EUR")));
    assertEquals(PaymentSaga.Outcome.COMPLETED, result.outcome());
    assertEquals(
        ReservationStatus.CONFIRMED,
        reservations.findById(reservation.id()).orElseThrow().status());
    assertEquals(1, gateway.charges().size());
  }

  @Test
  void compensatesWhenTheChargeFails() {
    gateway.fail = true;
    Reservation reservation =
        reserveRoom.handle(new ReserveRoom.Command(ROOM, STAY, "Ada Lovelace"));
    PaymentSaga.Result result =
        confirmPayment.handle(
            new ConfirmPayment.Command(reservation.id(), new Money(12000, "EUR")));
    assertEquals(PaymentSaga.Outcome.COMPENSATED, result.outcome());
    assertEquals(PaymentSaga.Step.CHARGE, result.failedStep());
    assertEquals(
        ReservationStatus.CANCELLED,
        reservations.findById(reservation.id()).orElseThrow().status());
    assertTrue(rooms.findById(ROOM).orElseThrow().holds().isEmpty());
    assertTrue(gateway.charges().isEmpty());
  }

  @Test
  void payingTwiceIsRejected() {
    Reservation reservation =
        reserveRoom.handle(new ReserveRoom.Command(ROOM, STAY, "Ada Lovelace"));
    confirmPayment.handle(new ConfirmPayment.Command(reservation.id(), new Money(12000, "EUR")));
    assertThrows(
        IllegalArgumentException.class,
        () ->
            confirmPayment.handle(
                new ConfirmPayment.Command(reservation.id(), new Money(1, "EUR"))));
  }

  @Test
  void confirmingAnUnknownReservationThrows() {
    NotFoundException error =
        assertThrows(
            NotFoundException.class,
            () ->
                confirmPayment.handle(
                    new ConfirmPayment.Command(ReservationId.of("res-404"), new Money(1, "EUR"))));
    assertEquals("NOT_FOUND", error.code());
  }
}
