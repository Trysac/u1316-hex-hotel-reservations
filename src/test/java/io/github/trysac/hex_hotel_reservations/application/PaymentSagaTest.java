package io.github.trysac.hex_hotel_reservations.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.trysac.hex_hotel_reservations.application.TestDoubles.FakePaymentGateway;
import io.github.trysac.hex_hotel_reservations.application.TestDoubles.FakeReservationRepository;
import io.github.trysac.hex_hotel_reservations.application.TestDoubles.FakeRoomRepository;
import io.github.trysac.hex_hotel_reservations.domain.Money;
import io.github.trysac.hex_hotel_reservations.domain.Reservation;
import io.github.trysac.hex_hotel_reservations.domain.ReservationId;
import io.github.trysac.hex_hotel_reservations.domain.ReservationStatus;
import io.github.trysac.hex_hotel_reservations.domain.Room;
import io.github.trysac.hex_hotel_reservations.domain.RoomId;
import io.github.trysac.hex_hotel_reservations.domain.Stay;
import java.time.LocalDate;
import java.util.Random;
import org.junit.jupiter.api.Test;

/** Tests of the payment saga, including 200 seeded runs with failures injected at each step. */
class PaymentSagaTest {

  private static final RoomId ROOM = RoomId.of("room-1");
  private static final Stay STAY =
      new Stay(LocalDate.parse("2027-03-01"), LocalDate.parse("2027-03-03"));

  private final FakeRoomRepository rooms = new FakeRoomRepository();
  private final FakeReservationRepository reservations = new FakeReservationRepository();
  private final FakePaymentGateway gateway = new FakePaymentGateway();
  private final PaymentSaga saga = new PaymentSaga(rooms, reservations, gateway);

  private Reservation reservation(String id) {
    return new Reservation(ReservationId.of(id), ROOM, STAY, "Ada Lovelace");
  }

  @Test
  void completesWhenEveryStepSucceeds() {
    rooms.save(new Room(ROOM));
    Reservation reservation = reservation("res-1");
    reservations.save(reservation);
    PaymentSaga.Result result = saga.run(reservation, new Money(9000, "EUR"));
    assertEquals(PaymentSaga.Outcome.COMPLETED, result.outcome());
    assertEquals(null, result.failedStep());
    assertEquals(null, result.failureMessage());
    assertTrue(result.chargeId() != null);
    assertEquals(
        ReservationStatus.CONFIRMED,
        reservations.findById(reservation.id()).orElseThrow().status());
    assertEquals(1, rooms.findById(ROOM).orElseThrow().holds().size());
    assertEquals(1, gateway.charges().size());
  }

  @Test
  void compensatesWhenHoldingTheRoomFails() {
    rooms.save(new Room(ROOM));
    rooms.failOnSave = true;
    Reservation reservation = reservation("res-1");
    reservations.save(reservation);
    PaymentSaga.Result result = saga.run(reservation, new Money(9000, "EUR"));
    assertEquals(PaymentSaga.Outcome.COMPENSATED, result.outcome());
    assertEquals(PaymentSaga.Step.HOLD_ROOM, result.failedStep());
    assertEquals(
        ReservationStatus.CANCELLED,
        reservations.findById(reservation.id()).orElseThrow().status());
    assertTrue(gateway.charges().isEmpty());
    assertTrue(rooms.findById(ROOM).orElseThrow().holds().isEmpty());
  }

  @Test
  void compensatesWhenTheChargeFails() {
    rooms.save(new Room(ROOM));
    gateway.fail = true;
    Reservation reservation = reservation("res-1");
    reservations.save(reservation);
    PaymentSaga.Result result = saga.run(reservation, new Money(9000, "EUR"));
    assertEquals(PaymentSaga.Outcome.COMPENSATED, result.outcome());
    assertEquals(PaymentSaga.Step.CHARGE, result.failedStep());
    assertTrue(rooms.findById(ROOM).orElseThrow().holds().isEmpty());
    assertTrue(gateway.charges().isEmpty());
    assertEquals(
        ReservationStatus.CANCELLED,
        reservations.findById(reservation.id()).orElseThrow().status());
  }

  @Test
  void compensatesWhenConfirmingFails() {
    rooms.save(new Room(ROOM));
    reservations.failOnConfirmedSave = true;
    Reservation reservation = reservation("res-1");
    reservations.save(reservation);
    PaymentSaga.Result result = saga.run(reservation, new Money(9000, "EUR"));
    assertEquals(PaymentSaga.Outcome.COMPENSATED, result.outcome());
    assertEquals(PaymentSaga.Step.CONFIRM, result.failedStep());
    assertTrue(gateway.charges().isEmpty());
    assertTrue(rooms.findById(ROOM).orElseThrow().holds().isEmpty());
    assertEquals(
        ReservationStatus.CANCELLED,
        reservations.findById(reservation.id()).orElseThrow().status());
  }

  @Test
  void rejectsNonPendingReservations() {
    rooms.save(new Room(ROOM));
    Reservation confirmed = reservation("res-1").confirm();
    reservations.save(confirmed);
    assertThrows(IllegalArgumentException.class, () -> saga.run(confirmed, new Money(1, "EUR")));
    assertThrows(NullPointerException.class, () -> saga.run(null, new Money(1, "EUR")));
    assertThrows(NullPointerException.class, () -> saga.run(reservation("res-2"), null));
  }

  @Test
  void twoHundredSeededRunsAlwaysEndCompletedOrCompensated() {
    for (int seed = 1; seed <= 200; seed++) {
      Random random = new Random(seed);
      int failure = random.nextInt(4);
      FakeRoomRepository seedRooms = new FakeRoomRepository();
      seedRooms.save(new Room(ROOM));
      FakeReservationRepository seedReservations = new FakeReservationRepository();
      FakePaymentGateway seedGateway = new FakePaymentGateway();
      if (failure == 0) {
        seedRooms.failOnSave = true;
      } else if (failure == 1) {
        seedGateway.fail = true;
      } else if (failure == 2) {
        seedReservations.failOnConfirmedSave = true;
      }
      Reservation reservation = reservation("res-" + seed);
      seedReservations.save(reservation);
      PaymentSaga.Result result =
          new PaymentSaga(seedRooms, seedReservations, seedGateway)
              .run(reservation, new Money(100, "EUR"));
      if (result.outcome() == PaymentSaga.Outcome.COMPLETED) {
        assertEquals(
            ReservationStatus.CONFIRMED,
            seedReservations.findById(reservation.id()).orElseThrow().status());
        assertEquals(1, seedRooms.findById(ROOM).orElseThrow().holds().size());
        assertEquals(1, seedGateway.charges().size());
      } else {
        assertEquals(PaymentSaga.Outcome.COMPENSATED, result.outcome());
        assertEquals(
            ReservationStatus.CANCELLED,
            seedReservations.findById(reservation.id()).orElseThrow().status());
        assertTrue(seedRooms.findById(ROOM).orElseThrow().holds().isEmpty());
        assertTrue(seedGateway.charges().isEmpty());
      }
    }
  }
}
