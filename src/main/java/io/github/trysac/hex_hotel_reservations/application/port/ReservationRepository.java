package io.github.trysac.hex_hotel_reservations.application.port;

import io.github.trysac.hex_hotel_reservations.domain.Reservation;
import io.github.trysac.hex_hotel_reservations.domain.ReservationId;
import io.github.trysac.hex_hotel_reservations.domain.RoomId;
import io.github.trysac.hex_hotel_reservations.domain.Stay;
import java.util.List;
import java.util.Optional;

/** Outbound port storing reservations. */
public interface ReservationRepository {

  /**
   * Stores the reservation, creating or updating it.
   *
   * @param reservation the reservation to store
   * @return the stored reservation
   */
  Reservation save(Reservation reservation);

  /**
   * Finds a reservation by id.
   *
   * @param id the reservation id
   * @return the reservation when found, otherwise empty
   */
  Optional<Reservation> findById(ReservationId id);

  /**
   * Finds the active reservations of the room that overlap the stay.
   *
   * @param roomId the room
   * @param stay the requested stay
   * @return the reservations overlapping the stay, never null
   */
  List<Reservation> findOverlapping(RoomId roomId, Stay stay);
}
