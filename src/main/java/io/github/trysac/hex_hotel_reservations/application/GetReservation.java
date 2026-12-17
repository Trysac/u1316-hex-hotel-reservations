package io.github.trysac.hex_hotel_reservations.application;

import io.github.trysac.hex_hotel_reservations.application.port.ReservationRepository;
import io.github.trysac.hex_hotel_reservations.domain.NotFoundException;
import io.github.trysac.hex_hotel_reservations.domain.Reservation;
import io.github.trysac.hex_hotel_reservations.domain.ReservationId;
import java.util.Objects;

/** Use case reading a single reservation. */
public final class GetReservation {

  private final ReservationRepository reservations;

  /**
   * Creates the use case.
   *
   * @param reservations the outbound port storing reservations
   */
  public GetReservation(ReservationRepository reservations) {
    this.reservations = Objects.requireNonNull(reservations, "reservations");
  }

  /**
   * Returns the reservation.
   *
   * @param id the reservation id
   * @return the reservation
   * @throws NotFoundException when the reservation is unknown
   */
  public Reservation handle(ReservationId id) {
    Objects.requireNonNull(id, "id");
    return reservations
        .findById(id)
        .orElseThrow(() -> new NotFoundException("reservation " + id.value()));
  }
}
