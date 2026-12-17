package io.github.trysac.hex_hotel_reservations.bootstrap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import io.github.trysac.hex_hotel_reservations.adapters.web.ReservationController;
import io.github.trysac.hex_hotel_reservations.domain.Room;
import io.github.trysac.hex_hotel_reservations.domain.RoomId;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

/** Tests of the composition root wiring. */
class CompositionRootTest {

  @Test
  void wiresAWorkingInMemoryStack() {
    CompositionRoot.App app = CompositionRoot.inMemory();
    assertNotNull(app.rooms());
    assertNotNull(app.reserveRoom());
    assertNotNull(app.cancelReservation());
    assertNotNull(app.confirmPayment());
    assertNotNull(app.getReservation());
    assertNotNull(app.controller());
    app.rooms().save(new Room(RoomId.of("room-1")));
    ResponseEntity<Object> created =
        app.controller()
            .create(
                new ReservationController.CreateReservationRequest(
                    "room-1", "2027-03-01", "2027-03-03", "Ada Lovelace"));
    assertEquals(HttpStatus.CREATED, created.getStatusCode());
    String id = ((ReservationController.ReservationResponse) created.getBody()).id();
    ResponseEntity<Object> paid =
        app.controller().pay(id, new ReservationController.PaymentRequest(5000, "EUR"));
    assertEquals("COMPLETED", ((ReservationController.PaymentResponse) paid.getBody()).outcome());
    ResponseEntity<Object> cancelled = app.controller().cancel(id);
    assertEquals(
        "CANCELLED", ((ReservationController.ReservationResponse) cancelled.getBody()).status());
  }
}
