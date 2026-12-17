package io.github.trysac.hex_hotel_reservations;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.trysac.hex_hotel_reservations.adapters.payment.InMemoryPaymentGateway;
import io.github.trysac.hex_hotel_reservations.adapters.persistence.InMemoryReservationRepository;
import io.github.trysac.hex_hotel_reservations.adapters.persistence.InMemoryRoomRepository;
import io.github.trysac.hex_hotel_reservations.adapters.web.ReservationController;
import io.github.trysac.hex_hotel_reservations.application.CancelReservation;
import io.github.trysac.hex_hotel_reservations.application.ConfirmPayment;
import io.github.trysac.hex_hotel_reservations.application.GetReservation;
import io.github.trysac.hex_hotel_reservations.application.PaymentSaga;
import io.github.trysac.hex_hotel_reservations.application.ReserveRoom;
import io.github.trysac.hex_hotel_reservations.application.port.PaymentGateway;
import io.github.trysac.hex_hotel_reservations.application.port.ReservationRepository;
import io.github.trysac.hex_hotel_reservations.application.port.RoomRepository;
import io.github.trysac.hex_hotel_reservations.bootstrap.CompositionRoot;
import io.github.trysac.hex_hotel_reservations.domain.Money;
import io.github.trysac.hex_hotel_reservations.domain.NotFoundException;
import io.github.trysac.hex_hotel_reservations.domain.PaymentFailedException;
import io.github.trysac.hex_hotel_reservations.domain.Reservation;
import io.github.trysac.hex_hotel_reservations.domain.ReservationId;
import io.github.trysac.hex_hotel_reservations.domain.Room;
import io.github.trysac.hex_hotel_reservations.domain.RoomId;
import io.github.trysac.hex_hotel_reservations.domain.Stay;
import java.lang.reflect.Method;
import java.time.LocalDate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;

/** Tests of the inbound REST adapter and the in-memory outbound adapters. */
class WebAdapterTest {

  private final CompositionRoot.App app = CompositionRoot.inMemory();

  @BeforeEach
  void seedRoom() {
    app.rooms().save(new Room(RoomId.of("deluxe-1")));
  }

  private ResponseEntity<Object> create(String checkIn, String checkOut) {
    return app.controller()
        .create(
            new ReservationController.CreateReservationRequest(
                "deluxe-1", checkIn, checkOut, "Ada Lovelace"));
  }

  private ReservationController.ReservationResponse body(ResponseEntity<Object> response) {
    return (ReservationController.ReservationResponse) response.getBody();
  }

  @Test
  void exposesTheEndpointPostReservations() throws NoSuchMethodException {
    // The REST contract under test is 'POST /reservations'.
    assertEquals(
        "/reservations",
        ReservationController.class.getAnnotation(RequestMapping.class).value()[0]);
    Method create =
        ReservationController.class.getMethod(
            "create", ReservationController.CreateReservationRequest.class);
    assertTrue(create.isAnnotationPresent(PostMapping.class));
  }

  @Test
  void createReturns201WithTheReservationId() {
    ResponseEntity<Object> response = create("2027-03-01", "2027-03-03");
    assertEquals(HttpStatus.CREATED, response.getStatusCode());
    ReservationController.ReservationResponse reservation = body(response);
    assertTrue(reservation.id() != null && !reservation.id().isBlank());
    assertEquals("PENDING", reservation.status());
  }

  @Test
  void createReturns409OnAnOverlappingStay() {
    create("2027-03-01", "2027-03-03");
    ResponseEntity<Object> response = create("2027-03-02", "2027-03-04");
    assertEquals(HttpStatus.CONFLICT, response.getStatusCode());
    ReservationController.ErrorResponse error =
        (ReservationController.ErrorResponse) response.getBody();
    assertEquals("OVERLAPPING_STAY", error.code());
  }

  @Test
  void createAllowsCheckInOnTheCheckOutDay() {
    create("2027-03-01", "2027-03-03");
    assertEquals(HttpStatus.CREATED, create("2027-03-03", "2027-03-05").getStatusCode());
  }

  @Test
  void createReturns400OnInvalidInput() {
    assertEquals(HttpStatus.BAD_REQUEST, create("not-a-date", "2027-03-03").getStatusCode());
    assertEquals(HttpStatus.BAD_REQUEST, create("2027-03-01", "").getStatusCode());
    assertEquals(HttpStatus.BAD_REQUEST, create("2027-03-03", "2027-03-01").getStatusCode());
    ResponseEntity<Object> blankRoom =
        app.controller()
            .create(
                new ReservationController.CreateReservationRequest(
                    " ", "2027-03-01", "2027-03-03", "Ada"));
    assertEquals(HttpStatus.BAD_REQUEST, blankRoom.getStatusCode());
  }

  @Test
  void createReturns404OnAnUnknownRoom() {
    ResponseEntity<Object> response =
        app.controller()
            .create(
                new ReservationController.CreateReservationRequest(
                    "room-404", "2027-03-01", "2027-03-03", "Ada"));
    assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode());
  }

  @Test
  void payConfirmsTheReservation() {
    String id = body(create("2027-03-01", "2027-03-03")).id();
    ResponseEntity<Object> response =
        app.controller().pay(id, new ReservationController.PaymentRequest(12000, "EUR"));
    assertEquals(HttpStatus.OK, response.getStatusCode());
    assertEquals(
        "COMPLETED", ((ReservationController.PaymentResponse) response.getBody()).outcome());
    assertEquals(
        "CONFIRMED",
        ((ReservationController.ReservationResponse) app.controller().get(id).getBody()).status());
  }

  @Test
  void payReportsCompensationWhenTheGatewayFails() {
    RoomRepository rooms = new InMemoryRoomRepository();
    ReservationRepository reservations = new InMemoryReservationRepository();
    rooms.save(new Room(RoomId.of("deluxe-1")));
    PaymentGateway failing =
        new PaymentGateway() {
          @Override
          public String charge(ReservationId reservationId, Money amount) {
            throw new PaymentFailedException("charge declined");
          }

          @Override
          public void refund(String chargeId) {}
        };
    PaymentSaga saga = new PaymentSaga(rooms, reservations, failing);
    ReservationController controller =
        new ReservationController(
            new ReserveRoom(rooms, reservations),
            new CancelReservation(rooms, reservations),
            new ConfirmPayment(reservations, saga),
            new GetReservation(reservations));
    ResponseEntity<Object> created =
        controller.create(
            new ReservationController.CreateReservationRequest(
                "deluxe-1", "2027-03-01", "2027-03-03", "Ada"));
    String id = ((ReservationController.ReservationResponse) created.getBody()).id();
    ResponseEntity<Object> paid =
        controller.pay(id, new ReservationController.PaymentRequest(100, "EUR"));
    assertEquals("COMPENSATED", ((ReservationController.PaymentResponse) paid.getBody()).outcome());
    assertEquals(
        "CANCELLED",
        ((ReservationController.ReservationResponse) controller.get(id).getBody()).status());
  }

  @Test
  void payReturns400And404ForBadRequests() {
    String id = body(create("2027-03-01", "2027-03-03")).id();
    assertEquals(
        HttpStatus.BAD_REQUEST,
        app.controller()
            .pay(id, new ReservationController.PaymentRequest(-1, "EUR"))
            .getStatusCode());
    assertEquals(
        HttpStatus.NOT_FOUND,
        app.controller()
            .pay("res-404", new ReservationController.PaymentRequest(1, "EUR"))
            .getStatusCode());
  }

  @Test
  void cancelAndGetReturn404ForUnknownReservations() {
    assertEquals(HttpStatus.NOT_FOUND, app.controller().cancel("res-404").getStatusCode());
    assertEquals(HttpStatus.NOT_FOUND, app.controller().get("res-404").getStatusCode());
    assertEquals(HttpStatus.BAD_REQUEST, app.controller().cancel(" ").getStatusCode());
  }

  @Test
  void cancelReturnsTheCancelledReservation() {
    String id = body(create("2027-03-01", "2027-03-03")).id();
    ResponseEntity<Object> response = app.controller().cancel(id);
    assertEquals(HttpStatus.OK, response.getStatusCode());
    assertEquals("CANCELLED", body(response).status());
  }

  @Test
  void inMemoryStoresEvictTheirEldestEntry() {
    InMemoryReservationRepository reservations = new InMemoryReservationRepository();
    Stay stay = new Stay(LocalDate.parse("2027-03-01"), LocalDate.parse("2027-03-03"));
    for (int i = 0; i <= InMemoryReservationRepository.MAX_ENTRIES; i++) {
      reservations.save(
          new Reservation(ReservationId.of("res-" + i), RoomId.of("room-1"), stay, "Ada Lovelace"));
    }
    assertTrue(reservations.findById(ReservationId.of("res-0")).isEmpty());
    assertTrue(
        reservations
            .findById(ReservationId.of("res-" + InMemoryReservationRepository.MAX_ENTRIES))
            .isPresent());

    InMemoryRoomRepository rooms = new InMemoryRoomRepository();
    for (int i = 0; i <= InMemoryRoomRepository.MAX_ENTRIES; i++) {
      rooms.save(new Room(RoomId.of("room-" + i)));
    }
    assertTrue(rooms.findById(RoomId.of("room-0")).isEmpty());

    InMemoryPaymentGateway gateway = new InMemoryPaymentGateway();
    for (int i = 0; i <= InMemoryPaymentGateway.MAX_CHARGES; i++) {
      gateway.charge(ReservationId.of("res-1"), new Money(1, "EUR"));
    }
    assertFalse(gateway.hasCharge("charge-1"));
    assertTrue(gateway.hasCharge("charge-" + (InMemoryPaymentGateway.MAX_CHARGES + 1)));
    assertEquals(InMemoryPaymentGateway.MAX_CHARGES, gateway.outstandingCharges().size());
  }

  @Test
  void refundOfAnUnknownChargeThrows() {
    InMemoryPaymentGateway gateway = new InMemoryPaymentGateway();
    assertThrows(NullPointerException.class, () -> gateway.charge(null, new Money(1, "EUR")));
    NotFoundException error =
        assertThrows(NotFoundException.class, () -> gateway.refund("charge-404"));
    assertEquals("NOT_FOUND", error.code());
  }
}
