package io.github.trysac.hex_hotel_reservations.adapters.persistence;

import io.github.trysac.hex_hotel_reservations.application.port.ReservationRepository;
import io.github.trysac.hex_hotel_reservations.domain.Reservation;
import io.github.trysac.hex_hotel_reservations.domain.ReservationId;
import io.github.trysac.hex_hotel_reservations.domain.ReservationStatus;
import io.github.trysac.hex_hotel_reservations.domain.RoomId;
import io.github.trysac.hex_hotel_reservations.domain.Stay;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;

/** Outbound adapter storing reservations in memory with a bounded store. */
public final class InMemoryReservationRepository implements ReservationRepository {

  /** Maximum number of stored reservations; the eldest entry is evicted beyond it. */
  public static final int MAX_ENTRIES = 10_000;

  private final Map<ReservationId, Reservation> store = new LinkedHashMap<>();

  /** Creates an empty repository. */
  public InMemoryReservationRepository() {}

  /**
   * Stores the reservation, creating or updating it.
   *
   * @param reservation the reservation to store
   * @return the stored reservation
   */
  @Override
  public synchronized Reservation save(Reservation reservation) {
    Objects.requireNonNull(reservation, "reservation");
    if (!store.containsKey(reservation.id()) && store.size() >= MAX_ENTRIES) {
      store.remove(store.keySet().iterator().next());
    }
    store.put(reservation.id(), reservation);
    return reservation;
  }

  /**
   * Finds a reservation by id.
   *
   * @param id the reservation id
   * @return the reservation when found, otherwise empty
   */
  @Override
  public synchronized Optional<Reservation> findById(ReservationId id) {
    Objects.requireNonNull(id, "id");
    return Optional.ofNullable(store.get(id));
  }

  /**
   * Finds the active reservations of the room that overlap the stay.
   *
   * @param roomId the room
   * @param stay the requested stay
   * @return the reservations overlapping the stay, never null
   */
  @Override
  public synchronized List<Reservation> findOverlapping(RoomId roomId, Stay stay) {
    Objects.requireNonNull(roomId, "roomId");
    Objects.requireNonNull(stay, "stay");
    return store.values().stream()
        .filter(
            reservation ->
                reservation.roomId().equals(roomId)
                    && reservation.status() != ReservationStatus.CANCELLED
                    && reservation.stay().overlaps(stay))
        .collect(Collectors.toList());
  }
}
