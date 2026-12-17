package io.github.trysac.hex_hotel_reservations.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Tests of the domain model: pure Java, no Spring, no container. */
class DomainModelTest {

  private static final LocalDate MARCH_1 = LocalDate.parse("2027-03-01");
  private static final LocalDate MARCH_2 = LocalDate.parse("2027-03-02");
  private static final LocalDate MARCH_3 = LocalDate.parse("2027-03-03");
  private static final LocalDate MARCH_4 = LocalDate.parse("2027-03-04");
  private static final LocalDate MARCH_5 = LocalDate.parse("2027-03-05");

  @Test
  void staysFromMarch1To3AndMarch2To4Overlap() {
    Stay first = new Stay(MARCH_1, MARCH_3);
    Stay second = new Stay(MARCH_2, MARCH_4);
    assertTrue(first.overlaps(second));
    assertTrue(second.overlaps(first));
  }

  @Test
  void checkoutOnMarch3AndCheckinOnMarch3DoNotOverlap() {
    Stay first = new Stay(MARCH_1, MARCH_3);
    Stay second = new Stay(MARCH_3, MARCH_5);
    assertFalse(first.overlaps(second));
    assertFalse(second.overlaps(first));
  }

  @Test
  void stayValidatesItsRange() {
    assertThrows(IllegalArgumentException.class, () -> new Stay(MARCH_1, MARCH_1));
    assertThrows(IllegalArgumentException.class, () -> new Stay(MARCH_3, MARCH_1));
    assertThrows(NullPointerException.class, () -> new Stay(null, MARCH_3));
    assertThrows(NullPointerException.class, () -> new Stay(MARCH_1, null));
    assertThrows(NullPointerException.class, () -> new Stay(MARCH_1, MARCH_3).overlaps(null));
  }

  @Test
  void bookingAnOverlappingStayThrows() {
    Room held = new Room(RoomId.of("room-1")).book(new Stay(MARCH_1, MARCH_3));
    OverlappingStayException error =
        assertThrows(OverlappingStayException.class, () -> held.book(new Stay(MARCH_2, MARCH_4)));
    assertEquals("OVERLAPPING_STAY", error.code());
    assertFalse(held.isAvailable(new Stay(MARCH_2, MARCH_4)));
    assertThrows(NullPointerException.class, () -> held.book(null));
  }

  @Test
  void bookingAdjacentStaysSucceeds() {
    Room room = new Room(RoomId.of("room-1"));
    Room held = room.book(new Stay(MARCH_1, MARCH_3));
    Room alsoHeld = held.book(new Stay(MARCH_3, MARCH_5));
    assertEquals(2, alsoHeld.holds().size());
    assertTrue(alsoHeld.isAvailable(new Stay(MARCH_5, MARCH_5.plusDays(1))));
  }

  @Test
  void holdsRaiseEventsAndReleaseIsANoOpWhenNotHeld() {
    Stay stay = new Stay(MARCH_1, MARCH_3);
    Room held = new Room(RoomId.of("room-1")).book(stay);
    assertEquals(1, held.events().size());
    assertTrue(held.events().get(0) instanceof DomainEvent.RoomHeld);
    Room released = held.release(stay);
    assertEquals(2, released.events().size());
    assertTrue(released.events().get(1) instanceof DomainEvent.RoomReleased);
    assertTrue(released.holds().isEmpty());
    assertSame(released, released.release(stay));
    assertThrows(NullPointerException.class, () -> released.release(null));
    assertThrows(NullPointerException.class, () -> released.isAvailable(null));
    assertThrows(NullPointerException.class, () -> new Room(null));
  }

  @Test
  void reservationMovesOnlyAlongItsLifecycle() {
    Reservation pending = pending();
    Reservation confirmed = pending.confirm();
    assertEquals(ReservationStatus.CONFIRMED, confirmed.status());
    Reservation checkedIn = confirmed.checkIn();
    assertEquals(ReservationStatus.CHECKED_IN, checkedIn.status());
    assertEquals(ReservationStatus.CHECKED_OUT, checkedIn.checkOut().status());
    assertEquals(ReservationStatus.CANCELLED, pending().cancel().status());
    assertEquals(ReservationStatus.CANCELLED, pending().confirm().cancel().status());
  }

  @Test
  void illegalTransitionsThrow() {
    List<Runnable> transitions =
        List.of(
            () -> pending().checkIn(),
            () -> pending().checkOut(),
            () -> pending().confirm().confirm(),
            () -> pending().confirm().checkOut(),
            () -> pending().confirm().checkIn().cancel(),
            () -> pending().confirm().checkIn().checkIn(),
            () -> pending().confirm().checkIn().checkOut().checkOut(),
            () -> pending().cancel().confirm(),
            () -> pending().cancel().cancel());
    for (Runnable transition : transitions) {
      IllegalReservationTransitionException error =
          assertThrows(IllegalReservationTransitionException.class, transition::run);
      assertEquals("ILLEGAL_RESERVATION_TRANSITION", error.code());
      assertTrue(error.getMessage().contains("cannot move reservation"));
    }
  }

  @Test
  void reservationRaisesEventsAndValidatesInput() {
    Reservation confirmed = pending().confirm();
    assertTrue(confirmed.events().get(0) instanceof DomainEvent.ReservationConfirmed);
    assertTrue(pending().cancel().events().get(0) instanceof DomainEvent.ReservationCancelled);
    assertThrows(
        IllegalArgumentException.class,
        () ->
            new Reservation(
                ReservationId.of("res-1"), RoomId.of("room-1"), new Stay(MARCH_1, MARCH_3), "   "));
    assertThrows(
        IllegalArgumentException.class,
        () ->
            new Reservation(
                ReservationId.of("res-1"),
                RoomId.of("room-1"),
                new Stay(MARCH_1, MARCH_3),
                "x".repeat(101)));
    assertThrows(
        NullPointerException.class,
        () ->
            Reservation.restore(
                ReservationId.of("res-1"),
                RoomId.of("room-1"),
                new Stay(MARCH_1, MARCH_3),
                "Ada Lovelace",
                null));
    Reservation restored =
        Reservation.restore(
            ReservationId.of("res-1"),
            RoomId.of("room-1"),
            new Stay(MARCH_1, MARCH_3),
            "Ada Lovelace",
            ReservationStatus.CONFIRMED);
    assertEquals(ReservationStatus.CONFIRMED, restored.status());
    assertEquals("Ada Lovelace", restored.guestName());
    assertNotNull(restored.events());
  }

  @Test
  void valueObjectsValidateTheirInput() {
    assertThrows(IllegalArgumentException.class, () -> RoomId.of(" "));
    assertThrows(IllegalArgumentException.class, () -> RoomId.of("x".repeat(65)));
    assertThrows(IllegalArgumentException.class, () -> ReservationId.of(""));
    assertFalse(ReservationId.random().value().isBlank());
    assertThrows(IllegalArgumentException.class, () -> new Money(-1, "EUR"));
    assertThrows(IllegalArgumentException.class, () -> new Money(Money.MAX_AMOUNT + 1, "EUR"));
    assertThrows(IllegalArgumentException.class, () -> new Money(1, "eur"));
    assertThrows(IllegalArgumentException.class, () -> new Money(1, "EURO"));
    assertEquals("NOT_FOUND", new NotFoundException("room room-1").code());
    assertTrue(new NotFoundException("room room-1").getMessage().contains("not found"));
    assertEquals("PAYMENT_FAILED", new PaymentFailedException("charge declined").code());
  }

  private Reservation pending() {
    return new Reservation(
        ReservationId.of("res-1"), RoomId.of("room-1"), new Stay(MARCH_1, MARCH_3), "Ada Lovelace");
  }
}
