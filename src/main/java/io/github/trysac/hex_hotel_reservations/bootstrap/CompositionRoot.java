package io.github.trysac.hex_hotel_reservations.bootstrap;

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

/**
 * The composition root: the only place where adapters meet use cases. It wires the in-memory stack
 * used by the tests, the examples and any embedder that does not need persistence.
 */
public final class CompositionRoot {

  private CompositionRoot() {}

  /**
   * A fully wired application.
   *
   * @param rooms the room repository, exposed to seed rooms
   * @param reserveRoom the use case creating reservations
   * @param cancelReservation the use case cancelling reservations
   * @param confirmPayment the use case running the payment saga
   * @param getReservation the use case reading reservations
   * @param controller the inbound REST adapter
   */
  public record App(
      RoomRepository rooms,
      ReserveRoom reserveRoom,
      CancelReservation cancelReservation,
      ConfirmPayment confirmPayment,
      GetReservation getReservation,
      ReservationController controller) {}

  /**
   * Wires the application with in-memory adapters.
   *
   * @return the wired application
   */
  public static App inMemory() {
    RoomRepository rooms = new InMemoryRoomRepository();
    ReservationRepository reservations = new InMemoryReservationRepository();
    PaymentGateway gateway = new InMemoryPaymentGateway();
    PaymentSaga saga = new PaymentSaga(rooms, reservations, gateway);
    ReserveRoom reserveRoom = new ReserveRoom(rooms, reservations);
    CancelReservation cancelReservation = new CancelReservation(rooms, reservations);
    ConfirmPayment confirmPayment = new ConfirmPayment(reservations, saga);
    GetReservation getReservation = new GetReservation(reservations);
    return new App(
        rooms,
        reserveRoom,
        cancelReservation,
        confirmPayment,
        getReservation,
        new ReservationController(reserveRoom, cancelReservation, confirmPayment, getReservation));
  }
}
