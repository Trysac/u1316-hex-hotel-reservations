package io.github.trysac.hex_hotel_reservations.application;

import io.github.trysac.hex_hotel_reservations.application.port.PaymentGateway;
import io.github.trysac.hex_hotel_reservations.application.port.ReservationRepository;
import io.github.trysac.hex_hotel_reservations.application.port.RoomRepository;
import io.github.trysac.hex_hotel_reservations.domain.Money;
import io.github.trysac.hex_hotel_reservations.domain.PaymentFailedException;
import io.github.trysac.hex_hotel_reservations.domain.Reservation;
import io.github.trysac.hex_hotel_reservations.domain.ReservationId;
import io.github.trysac.hex_hotel_reservations.domain.ReservationStatus;
import io.github.trysac.hex_hotel_reservations.domain.Room;
import io.github.trysac.hex_hotel_reservations.domain.RoomId;
import io.github.trysac.hex_hotel_reservations.domain.Stay;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** Hand-written test doubles of the outbound ports used by the application tests. */
final class TestDoubles {

  private TestDoubles() {}

  /** In-memory fake of {@link RoomRepository} with an injectable save failure. */
  static final class FakeRoomRepository implements RoomRepository {

    private final Map<RoomId, Room> store = new HashMap<>();
    boolean failOnSave;

    @Override
    public Room save(Room room) {
      if (failOnSave) {
        throw new IllegalStateException("injected hold failure");
      }
      store.put(room.id(), room);
      return room;
    }

    @Override
    public Optional<Room> findById(RoomId id) {
      return Optional.ofNullable(store.get(id));
    }
  }

  /** In-memory fake of {@link ReservationRepository} with an injectable confirm failure. */
  static final class FakeReservationRepository implements ReservationRepository {

    private final Map<ReservationId, Reservation> store = new HashMap<>();
    boolean failOnConfirmedSave;

    @Override
    public Reservation save(Reservation reservation) {
      if (failOnConfirmedSave && reservation.status() == ReservationStatus.CONFIRMED) {
        throw new IllegalStateException("injected confirm failure");
      }
      store.put(reservation.id(), reservation);
      return reservation;
    }

    @Override
    public Optional<Reservation> findById(ReservationId id) {
      return Optional.ofNullable(store.get(id));
    }

    @Override
    public List<Reservation> findOverlapping(RoomId roomId, Stay stay) {
      return store.values().stream()
          .filter(
              reservation ->
                  reservation.roomId().equals(roomId)
                      && reservation.status() != ReservationStatus.CANCELLED
                      && reservation.stay().overlaps(stay))
          .toList();
    }
  }

  /** In-memory fake of {@link PaymentGateway} with an injectable charge failure. */
  static final class FakePaymentGateway implements PaymentGateway {

    private final Set<String> charges = new LinkedHashSet<>();
    private long counter;
    boolean fail;

    @Override
    public String charge(ReservationId reservationId, Money amount) {
      if (fail) {
        throw new PaymentFailedException("charge declined");
      }
      String chargeId = "charge-" + ++counter;
      charges.add(chargeId);
      return chargeId;
    }

    @Override
    public void refund(String chargeId) {
      charges.remove(chargeId);
    }

    Set<String> charges() {
      return Set.copyOf(charges);
    }
  }
}
