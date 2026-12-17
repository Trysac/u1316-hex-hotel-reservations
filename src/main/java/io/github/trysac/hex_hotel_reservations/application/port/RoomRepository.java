package io.github.trysac.hex_hotel_reservations.application.port;

import io.github.trysac.hex_hotel_reservations.domain.Room;
import io.github.trysac.hex_hotel_reservations.domain.RoomId;
import java.util.Optional;

/** Outbound port storing rooms. */
public interface RoomRepository {

  /**
   * Stores the room, creating or updating it.
   *
   * @param room the room to store
   * @return the stored room
   */
  Room save(Room room);

  /**
   * Finds a room by id.
   *
   * @param id the room id
   * @return the room when found, otherwise empty
   */
  Optional<Room> findById(RoomId id);
}
