package io.github.trysac.hex_hotel_reservations.adapters.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.trysac.hex_hotel_reservations.domain.OverlappingStayException;
import io.github.trysac.hex_hotel_reservations.domain.Reservation;
import io.github.trysac.hex_hotel_reservations.domain.ReservationId;
import io.github.trysac.hex_hotel_reservations.domain.ReservationStatus;
import io.github.trysac.hex_hotel_reservations.domain.RoomId;
import io.github.trysac.hex_hotel_reservations.domain.Stay;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * Integration test of the PostgreSQL adapter. It starts a Testcontainers PostgreSQL when Docker is
 * available and skips with a visible warning otherwise, so the local gates pass offline.
 */
@Testcontainers(disabledWithoutDocker = true)
class PostgresReservationRepositoryTest {

  @Container
  static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

  static PostgresReservationRepository repository;

  @BeforeAll
  static void start() {
    DriverManagerDataSource dataSource =
        new DriverManagerDataSource(
            POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
    JdbcTemplate jdbc = new JdbcTemplate(dataSource);
    jdbc.execute(PostgresReservationRepository.SCHEMA_SQL);
    repository = new PostgresReservationRepository(jdbc);
  }

  private Reservation reservation(String id, String roomId, String checkIn, String checkOut) {
    return new Reservation(
        ReservationId.of(id),
        RoomId.of(roomId),
        new Stay(LocalDate.parse(checkIn), LocalDate.parse(checkOut)),
        "Ada Lovelace");
  }

  @Test
  void savesAndFindsAReservation() {
    Reservation reservation = reservation("res-1", "room-1", "2027-03-01", "2027-03-03");
    repository.save(reservation);
    repository.save(reservation.confirm());
    assertEquals(
        ReservationStatus.CONFIRMED,
        repository.findById(ReservationId.of("res-1")).orElseThrow().status());
    assertEquals(
        "Ada Lovelace", repository.findById(ReservationId.of("res-1")).orElseThrow().guestName());
  }

  @Test
  void findsOverlappingStaysAndSkipsCancelledOnes() {
    repository.save(reservation("res-2", "room-2", "2027-03-01", "2027-03-03"));
    repository.save(reservation("res-3", "room-2", "2027-03-05", "2027-03-07"));
    repository.save(reservation("res-4", "room-2", "2027-03-02", "2027-03-04").cancel());
    List<Reservation> overlapping =
        repository.findOverlapping(
            RoomId.of("room-2"),
            new Stay(LocalDate.parse("2027-03-02"), LocalDate.parse("2027-03-04")));
    assertEquals(1, overlapping.size());
    assertTrue(
        overlapping.stream().anyMatch(reservation -> reservation.id().value().equals("res-2")));
    assertTrue(
        overlapping.stream().noneMatch(reservation -> reservation.id().value().equals("res-4")));
  }

  @Test
  void rejectsSavingAnOverlappingActiveStayAtomically() {
    repository.save(reservation("res-5", "room-3", "2027-03-01", "2027-03-03"));
    OverlappingStayException error =
        assertThrows(
            OverlappingStayException.class,
            () -> repository.save(reservation("res-6", "room-3", "2027-03-02", "2027-03-04")));
    assertEquals("OVERLAPPING_STAY", error.code());
    assertTrue(repository.findById(ReservationId.of("res-6")).isEmpty());
  }

  @Test
  void unknownIdIsEmpty() {
    assertTrue(repository.findById(ReservationId.of("res-404")).isEmpty());
  }
}
