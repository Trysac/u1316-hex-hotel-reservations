package io.github.trysac.hex_hotel_reservations.adapters.persistence;

import io.github.trysac.hex_hotel_reservations.application.port.ReservationRepository;
import io.github.trysac.hex_hotel_reservations.domain.OverlappingStayException;
import io.github.trysac.hex_hotel_reservations.domain.Reservation;
import io.github.trysac.hex_hotel_reservations.domain.ReservationId;
import io.github.trysac.hex_hotel_reservations.domain.ReservationStatus;
import io.github.trysac.hex_hotel_reservations.domain.RoomId;
import io.github.trysac.hex_hotel_reservations.domain.Stay;
import java.sql.Date;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

/** Outbound adapter storing reservations in PostgreSQL. */
public final class PostgresReservationRepository implements ReservationRepository {

  /** The schema the adapter expects; executed once at startup. */
  public static final String SCHEMA_SQL =
      "CREATE EXTENSION IF NOT EXISTS btree_gist; "
          + "CREATE TABLE IF NOT EXISTS reservations ("
          + "id VARCHAR(64) PRIMARY KEY, "
          + "room_id VARCHAR(64) NOT NULL, "
          + "check_in DATE NOT NULL, "
          + "check_out DATE NOT NULL, "
          + "guest_name VARCHAR(100) NOT NULL, "
          + "status VARCHAR(16) NOT NULL, "
          + "CONSTRAINT no_overlap EXCLUDE USING gist ("
          + "room_id WITH =, "
          + "daterange(check_in, check_out, '[)') WITH &&) "
          + "WHERE (status <> 'CANCELLED'))";

  private static final String UPSERT_SQL =
      "INSERT INTO reservations (id, room_id, check_in, check_out, guest_name, status) "
          + "VALUES (?, ?, ?, ?, ?, ?) "
          + "ON CONFLICT (id) DO UPDATE SET "
          + "room_id = EXCLUDED.room_id, "
          + "check_in = EXCLUDED.check_in, "
          + "check_out = EXCLUDED.check_out, "
          + "guest_name = EXCLUDED.guest_name, "
          + "status = EXCLUDED.status";

  private static final String FIND_BY_ID_SQL =
      "SELECT id, room_id, check_in, check_out, guest_name, status FROM reservations WHERE id = ?";

  private static final String FIND_OVERLAPPING_SQL =
      "SELECT id, room_id, check_in, check_out, guest_name, status FROM reservations "
          + "WHERE room_id = ? AND status <> 'CANCELLED' AND check_in < ? AND ? < check_out";

  private final JdbcTemplate jdbc;

  /**
   * Creates the adapter.
   *
   * @param jdbc the template used to access PostgreSQL
   */
  public PostgresReservationRepository(JdbcTemplate jdbc) {
    this.jdbc = Objects.requireNonNull(jdbc, "jdbc");
  }

  /**
   * Stores the reservation, creating or updating it.
   *
   * @param reservation the reservation to store
   * @return the stored reservation
   */
  @Override
  public Reservation save(Reservation reservation) {
    Objects.requireNonNull(reservation, "reservation");
    try {
      jdbc.update(
          UPSERT_SQL,
          reservation.id().value(),
          reservation.roomId().value(),
          Date.valueOf(reservation.stay().checkIn()),
          Date.valueOf(reservation.stay().checkOut()),
          reservation.guestName(),
          reservation.status().name());
    } catch (DataIntegrityViolationException e) {
      // The exclusion constraint no_overlap rejected an overlapping active stay atomically.
      throw new OverlappingStayException("a reservation already covers the requested stay");
    }
    return reservation;
  }

  /**
   * Finds a reservation by id.
   *
   * @param id the reservation id
   * @return the reservation when found, otherwise empty
   */
  @Override
  public Optional<Reservation> findById(ReservationId id) {
    Objects.requireNonNull(id, "id");
    List<Reservation> found = jdbc.query(FIND_BY_ID_SQL, this::mapRow, id.value());
    return found.stream().findFirst();
  }

  /**
   * Finds the active reservations of the room that overlap the stay.
   *
   * @param roomId the room
   * @param stay the requested stay
   * @return the reservations overlapping the stay, never null
   */
  @Override
  public List<Reservation> findOverlapping(RoomId roomId, Stay stay) {
    Objects.requireNonNull(roomId, "roomId");
    Objects.requireNonNull(stay, "stay");
    return jdbc.query(
        FIND_OVERLAPPING_SQL,
        this::mapRow,
        roomId.value(),
        Date.valueOf(stay.checkOut()),
        Date.valueOf(stay.checkIn()));
  }

  private Reservation mapRow(ResultSet rs, int rowNum) throws SQLException {
    return Reservation.restore(
        ReservationId.of(rs.getString("id")),
        RoomId.of(rs.getString("room_id")),
        new Stay(rs.getDate("check_in").toLocalDate(), rs.getDate("check_out").toLocalDate()),
        rs.getString("guest_name"),
        ReservationStatus.valueOf(rs.getString("status")));
  }
}
