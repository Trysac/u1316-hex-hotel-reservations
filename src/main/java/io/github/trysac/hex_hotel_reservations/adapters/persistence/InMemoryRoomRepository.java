package io.github.trysac.hex_hotel_reservations.adapters.persistence;

import io.github.trysac.hex_hotel_reservations.application.port.RoomRepository;
import io.github.trysac.hex_hotel_reservations.domain.Room;
import io.github.trysac.hex_hotel_reservations.domain.RoomId;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/** Outbound adapter storing rooms in memory with a bounded store. */
public final class InMemoryRoomRepository implements RoomRepository {

  /** Maximum number of stored rooms; the eldest entry is evicted beyond it. */
  public static final int MAX_ENTRIES = 10_000;

  private final Map<RoomId, Room> store = new LinkedHashMap<>();

  /** Creates an empty repository. */
  public InMemoryRoomRepository() {}

  /**
   * Stores the room, creating or updating it.
   *
   * @param room the room to store
   * @return the stored room
   */
  @Override
  public synchronized Room save(Room room) {
    Objects.requireNonNull(room, "room");
    if (!store.containsKey(room.id()) && store.size() >= MAX_ENTRIES) {
      store.remove(store.keySet().iterator().next());
    }
    store.put(room.id(), room);
    return room;
  }

  /**
   * Finds a room by id.
   *
   * @param id the room id
   * @return the room when found, otherwise empty
   */
  @Override
  public synchronized Optional<Room> findById(RoomId id) {
    Objects.requireNonNull(id, "id");
    return Optional.ofNullable(store.get(id));
  }
}
