package io.github.trysac.hex_hotel_reservations.application;

import io.github.trysac.hex_hotel_reservations.application.port.ReservationRepository;
import io.github.trysac.hex_hotel_reservations.application.port.RoomRepository;
import io.github.trysac.hex_hotel_reservations.domain.NotFoundException;
import io.github.trysac.hex_hotel_reservations.domain.OverlappingStayException;
import io.github.trysac.hex_hotel_reservations.domain.Reservation;
import io.github.trysac.hex_hotel_reservations.domain.ReservationId;
import io.github.trysac.hex_hotel_reservations.domain.Room;
import io.github.trysac.hex_hotel_reservations.domain.RoomId;
import io.github.trysac.hex_hotel_reservations.domain.Stay;
import java.util.Objects;

/** Use case creating a pending reservation for a room and stay. */
public final class ReserveRoom {

  /**
   * Command of this use case.
   *
   * @param roomId the room to reserve
   * @param stay the requested stay
   * @param guestName the name of the guest
   */
  public record Command(RoomId roomId, Stay stay, String guestName) {}

  private final RoomRepository rooms;
  private final ReservationRepository reservations;

  /**
   * Creates the use case.
   *
   * @param rooms the outbound port storing rooms
   * @param reservations the outbound port storing reservations
   */
  public ReserveRoom(RoomRepository rooms, ReservationRepository reservations) {
    this.rooms = Objects.requireNonNull(rooms, "rooms");
    this.reservations = Objects.requireNonNull(reservations, "reservations");
  }

  /**
   * Creates a pending reservation for the requested stay.
   *
   * @param command the command to execute
   * @return the stored pending reservation
   * @throws NotFoundException when the room is unknown
   * @throws OverlappingStayException when the stay overlaps an existing reservation
   */
  public Reservation handle(Command command) {
    Objects.requireNonNull(command, "command");
    Room room =
        rooms
            .findById(command.roomId())
            .orElseThrow(() -> new NotFoundException("room " + command.roomId().value()));
    // The check and the save run atomically: on the repository lock for the in-memory adapters,
    // and on the exclusion constraint of the PostgreSQL schema for the persistent adapter.
    synchronized (reservations) {
      if (!room.isAvailable(command.stay())
          || !reservations.findOverlapping(command.roomId(), command.stay()).isEmpty()) {
        throw new OverlappingStayException("a reservation already covers the requested stay");
      }
      Reservation reservation =
          new Reservation(
              ReservationId.random(), command.roomId(), command.stay(), command.guestName());
      return reservations.save(reservation);
    }
  }
}
