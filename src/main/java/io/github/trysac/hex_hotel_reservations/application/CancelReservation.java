package io.github.trysac.hex_hotel_reservations.application;

import io.github.trysac.hex_hotel_reservations.application.port.ReservationRepository;
import io.github.trysac.hex_hotel_reservations.application.port.RoomRepository;
import io.github.trysac.hex_hotel_reservations.domain.NotFoundException;
import io.github.trysac.hex_hotel_reservations.domain.Reservation;
import io.github.trysac.hex_hotel_reservations.domain.ReservationId;
import java.util.Objects;

/** Use case cancelling a reservation and releasing the hold on its room. */
public final class CancelReservation {

  private final RoomRepository rooms;
  private final ReservationRepository reservations;

  /**
   * Creates the use case.
   *
   * @param rooms the outbound port storing rooms
   * @param reservations the outbound port storing reservations
   */
  public CancelReservation(RoomRepository rooms, ReservationRepository reservations) {
    this.rooms = Objects.requireNonNull(rooms, "rooms");
    this.reservations = Objects.requireNonNull(reservations, "reservations");
  }

  /**
   * Cancels the reservation and releases the hold on its room.
   *
   * @param id the reservation id
   * @return the cancelled reservation
   * @throws NotFoundException when the reservation is unknown
   */
  public Reservation handle(ReservationId id) {
    Objects.requireNonNull(id, "id");
    Reservation cancelled =
        reservations
            .findById(id)
            .orElseThrow(() -> new NotFoundException("reservation " + id.value()))
            .cancel();
    reservations.save(cancelled);
    rooms
        .findById(cancelled.roomId())
        .ifPresent(room -> rooms.save(room.release(cancelled.stay())));
    return cancelled;
  }
}
