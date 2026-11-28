package emino.backend.store.objectrelational;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

import emino.backend.models.Admin;
import emino.backend.models.BranchOffice;
import emino.backend.models.Company;
import emino.backend.models.Employee;
import emino.backend.models.Massage;
import emino.backend.models.MassageForCompany;
import emino.backend.models.NoteFromVisit;
import emino.backend.models.Reservation;
import emino.backend.models.Review;
import emino.backend.models.Room;
import emino.backend.models.Shift;
import emino.backend.models.Status;
import emino.backend.models.Symptom;
import emino.backend.models.User;
import emino.backend.models.UserRole;

/**
 * Składa obiekty encji z wierszy bazy obiektowo-relacyjnej.
 * <p>
 * Instancja żyje przez jedno wywołanie store'a: powiązane obiekty (firma, placówka,
 * pracownik...) są ładowane raz i współdzielone, dzięki czemu graf obiektów wygląda
 * tak samo jak w JPA, a liczba zapytań pozostaje mała.
 * Wiersze są najpierw w całości czytane do rekordów, a dopiero potem rozwiązywane są
 * referencje – żadne zapytanie nie jest wykonywane w trakcie czytania innego.
 */
final class OrEntityLoader {

    static final ZoneId ZONE = ZoneId.of("Europe/Warsaw");

    static final String COMPANY_SELECT =
            "SELECT c.id, c.name, c.company_city AS city FROM company c";
    static final String BRANCH_SELECT =
            "SELECT b.id, b.company_id, b.name, (b.address).street AS street, (b.address).city AS city FROM branch_office b";
    static final String ROOM_SELECT =
            "SELECT r.id, r.branch_office_id, r.room_number FROM room r";
    static final String MASSAGE_SELECT =
            "SELECT m.id, m.name FROM massage m";
    static final String SYMPTOM_SELECT =
            "SELECT s.id, s.name FROM symptom s";
    static final String OFFER_SELECT =
            "SELECT o.id, o.company_id, o.massage_id, o.price, o.image_url FROM massage_for_company o";
    static final String USER_SELECT =
            "SELECT u.id, u.email, u.password_hash, u.name, u.surname, u.date_of_birth, u.role,"
            + " u.branch_office_id, u.phone_number, u.company_id FROM user_account u";
    static final String SHIFT_SELECT =
            "SELECT s.id, s.room_id, s.assigned_employee_id, s.start_time, s.end_time FROM shift_details s";
    static final String RESERVATION_SELECT =
            "SELECT r.id, r.customer_id, r.shift_id, r.massage_for_company_id, r.status FROM reservation r";
    static final String NOTE_SELECT =
            "SELECT n.id, n.reservation_id, n.content,"
            + " (n.date_of_creation AT TIME ZONE 'Europe/Warsaw')::date AS created_on FROM note_from_visit n";
    static final String REVIEW_SELECT =
            "SELECT v.id, v.reservation_id, v.rating, v.comment,"
            + " (v.date_of_creation AT TIME ZONE 'Europe/Warsaw')::date AS created_on FROM review v";

    private record CompanyRow(long id, String name, String city) {}
    private record BranchRow(long id, long companyId, String name, String street, String city) {}
    private record RoomRow(long id, long branchOfficeId, String roomNumber) {}
    private record MassageRow(long id, String name) {}
    private record SymptomRow(long id, String name) {}
    private record OfferRow(long id, long companyId, long massageId, BigDecimal price, String imageUrl) {}
    private record UserRow(long id, String email, String passwordHash, String name, String surname,
            LocalDate dateOfBirth, String role, Long branchOfficeId, String phoneNumber, Long companyId) {}
    private record ShiftRow(long id, long roomId, Long employeeId, LocalDateTime start, LocalDateTime end) {}
    private record ReservationRow(long id, long customerId, long shiftId, long offerId, String status) {}
    private record NoteRow(long id, long reservationId, String content, LocalDate createdOn) {}
    private record ReviewRow(long id, long reservationId, int rating, String comment, LocalDate createdOn) {}

    private final NamedParameterJdbcTemplate jdbc;

    private final Map<Long, Company> companies = new HashMap<>();
    private final Map<Long, BranchOffice> branches = new HashMap<>();
    private final Map<Long, Room> rooms = new HashMap<>();
    private final Map<Long, Massage> massages = new HashMap<>();
    private final Map<Long, Symptom> symptoms = new HashMap<>();
    private final Map<Long, MassageForCompany> offers = new HashMap<>();
    private final Map<Long, User> users = new HashMap<>();
    private final Map<Long, Shift> shifts = new HashMap<>();
    private final Map<Long, Reservation> reservations = new HashMap<>();
    private final Map<Long, NoteFromVisit> notes = new HashMap<>();
    private final Map<Long, Review> reviews = new HashMap<>();

    OrEntityLoader(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    // ------------------------------------------------------------------
    // Konwersje czasu (zakresy tstzrange <-> LocalDateTime w strefie salonu)
    // ------------------------------------------------------------------

    static OffsetDateTime toDb(LocalDateTime value) {
        return value == null ? null : value.atZone(ZONE).toOffsetDateTime();
    }

    static LocalDateTime fromDb(OffsetDateTime value) {
        return value == null ? null : value.atZoneSameInstant(ZONE).toLocalDateTime();
    }

    // ------------------------------------------------------------------
    // Zapytania (fragment "where" zawiera WHERE / ORDER BY / LIMIT)
    // ------------------------------------------------------------------

    List<Company> companies(String where, Map<String, ?> params) {
        return load(COMPANY_SELECT + where, params,
                (rs, i) -> new CompanyRow(rs.getLong("id"), rs.getString("name"), rs.getString("city")),
                this::company);
    }

    List<BranchOffice> branchOffices(String where, Map<String, ?> params) {
        return load(BRANCH_SELECT + where, params,
                (rs, i) -> new BranchRow(rs.getLong("id"), rs.getLong("company_id"), rs.getString("name"),
                        rs.getString("street"), rs.getString("city")),
                this::branchOffice);
    }

    List<Room> rooms(String where, Map<String, ?> params) {
        return load(ROOM_SELECT + where, params,
                (rs, i) -> new RoomRow(rs.getLong("id"), rs.getLong("branch_office_id"), rs.getString("room_number")),
                this::room);
    }

    List<Massage> massages(String where, Map<String, ?> params) {
        return load(MASSAGE_SELECT + where, params,
                (rs, i) -> new MassageRow(rs.getLong("id"), rs.getString("name")),
                this::massage);
    }

    List<Symptom> symptoms(String where, Map<String, ?> params) {
        return load(SYMPTOM_SELECT + where, params,
                (rs, i) -> new SymptomRow(rs.getLong("id"), rs.getString("name")),
                this::symptom);
    }

    List<MassageForCompany> offers(String where, Map<String, ?> params) {
        return load(OFFER_SELECT + where, params,
                (rs, i) -> new OfferRow(rs.getLong("id"), rs.getLong("company_id"), rs.getLong("massage_id"),
                        rs.getBigDecimal("price"), rs.getString("image_url")),
                this::offer);
    }

    List<User> users(String where, Map<String, ?> params) {
        return load(USER_SELECT + where, params,
                (rs, i) -> new UserRow(rs.getLong("id"), rs.getString("email"), rs.getString("password_hash"),
                        rs.getString("name"), rs.getString("surname"), rs.getObject("date_of_birth", LocalDate.class),
                        rs.getString("role"), rs.getObject("branch_office_id", Long.class),
                        rs.getString("phone_number"), rs.getObject("company_id", Long.class)),
                this::user);
    }

    List<Shift> shifts(String where, Map<String, ?> params) {
        return load(SHIFT_SELECT + where, params,
                (rs, i) -> new ShiftRow(rs.getLong("id"), rs.getLong("room_id"),
                        rs.getObject("assigned_employee_id", Long.class),
                        fromDb(rs.getObject("start_time", OffsetDateTime.class)),
                        fromDb(rs.getObject("end_time", OffsetDateTime.class))),
                this::shift);
    }

    List<Reservation> reservations(String where, Map<String, ?> params) {
        return load(RESERVATION_SELECT + where, params,
                (rs, i) -> new ReservationRow(rs.getLong("id"), rs.getLong("customer_id"), rs.getLong("shift_id"),
                        rs.getLong("massage_for_company_id"), rs.getString("status")),
                this::reservation);
    }

    List<NoteFromVisit> notes(String where, Map<String, ?> params) {
        return load(NOTE_SELECT + where, params,
                (rs, i) -> new NoteRow(rs.getLong("id"), rs.getLong("reservation_id"), rs.getString("content"),
                        rs.getObject("created_on", LocalDate.class)),
                this::note);
    }

    List<Review> reviews(String where, Map<String, ?> params) {
        return load(REVIEW_SELECT + where, params,
                (rs, i) -> new ReviewRow(rs.getLong("id"), rs.getLong("reservation_id"), rs.getInt("rating"),
                        rs.getString("comment"), rs.getObject("created_on", LocalDate.class)),
                this::review);
    }

    // ------------------------------------------------------------------
    // Pojedyncze obiekty po identyfikatorze (z cache)
    // ------------------------------------------------------------------

    Company company(Long id) {
        return byId(companies, id, () -> companies(" WHERE c.id = :id", Map.of("id", id)));
    }

    BranchOffice branchOffice(Long id) {
        return byId(branches, id, () -> branchOffices(" WHERE b.id = :id", Map.of("id", id)));
    }

    Room room(Long id) {
        return byId(rooms, id, () -> rooms(" WHERE r.id = :id", Map.of("id", id)));
    }

    Massage massage(Long id) {
        return byId(massages, id, () -> massages(" WHERE m.id = :id", Map.of("id", id)));
    }

    Symptom symptom(Long id) {
        return byId(symptoms, id, () -> symptoms(" WHERE s.id = :id", Map.of("id", id)));
    }

    MassageForCompany offer(Long id) {
        return byId(offers, id, () -> offers(" WHERE o.id = :id", Map.of("id", id)));
    }

    User user(Long id) {
        return byId(users, id, () -> users(" WHERE u.id = :id", Map.of("id", id)));
    }

    Shift shift(Long id) {
        return byId(shifts, id, () -> shifts(" WHERE s.id = :id", Map.of("id", id)));
    }

    Reservation reservation(Long id) {
        return byId(reservations, id, () -> reservations(" WHERE r.id = :id", Map.of("id", id)));
    }

    NoteFromVisit note(Long id) {
        return byId(notes, id, () -> notes(" WHERE n.id = :id", Map.of("id", id)));
    }

    Review review(Long id) {
        return byId(reviews, id, () -> reviews(" WHERE v.id = :id", Map.of("id", id)));
    }

    // ------------------------------------------------------------------
    // Budowanie obiektów z wierszy
    // ------------------------------------------------------------------

    private Company company(CompanyRow row) {
        return cached(companies, row.id(), () -> {
            Company company = new Company();
            company.setId(row.id());
            company.setName(row.name());
            company.setCity(row.city());
            return company;
        });
    }

    private BranchOffice branchOffice(BranchRow row) {
        return cached(branches, row.id(), () -> {
            BranchOffice branchOffice = new BranchOffice();
            branchOffice.setId(row.id());
            branchOffice.setName(row.name());
            branchOffice.setAddress(row.street());
            branchOffice.setCity(row.city());
            branchOffice.setCompany(company(row.companyId()));
            return branchOffice;
        });
    }

    private Room room(RoomRow row) {
        return cached(rooms, row.id(), () -> {
            Room room = new Room();
            room.setId(row.id());
            room.setRoomNumber(row.roomNumber());
            room.setBranchOffice(branchOffice(row.branchOfficeId()));
            return room;
        });
    }

    private Massage massage(MassageRow row) {
        return cached(massages, row.id(), () -> {
            Massage massage = new Massage();
            massage.setId(row.id());
            massage.setName(row.name());
            return massage;
        });
    }

    private Symptom symptom(SymptomRow row) {
        return cached(symptoms, row.id(), () -> {
            Symptom symptom = new Symptom();
            symptom.setId(row.id());
            symptom.setName(row.name());
            return symptom;
        });
    }

    private MassageForCompany offer(OfferRow row) {
        return cached(offers, row.id(), () -> {
            MassageForCompany offer = new MassageForCompany();
            offer.setId(row.id());
            offer.setPrice(row.price().intValue());
            offer.setImageUrl(row.imageUrl());
            offer.setMassage(massage(row.massageId()));
            offer.setCompany(company(row.companyId()));
            return offer;
        });
    }

    private User user(UserRow row) {
        User existing = users.get(row.id());
        if (existing != null) {
            return existing;
        }
        UserRole role = UserRole.valueOf(row.role());
        User user = switch (role) {
            case ADMIN -> {
                Admin admin = new Admin();
                admin.setCompany(company(row.companyId()));
                yield admin;
            }
            case EMPLOYEE -> {
                Employee employee = new Employee();
                BranchOffice branchOffice = branchOffice(row.branchOfficeId());
                employee.setBranchOffice(branchOffice);
                employee.setCompany(branchOffice.getCompany());
                employee.setPhoneNumber(row.phoneNumber());
                yield employee;
            }
            case USER -> new User();
        };
        user.setId(row.id());
        user.setEmail(row.email());
        user.setPassword(row.passwordHash());
        user.setName(row.name());
        user.setSurname(row.surname());
        user.setDateOfBirth(row.dateOfBirth());
        user.setRole(role);
        users.put(row.id(), user);

        if (user instanceof Employee employee) {
            employee.setMassagesToHandle(new HashSet<>(offers(
                    " WHERE o.id IN (SELECT h.massage_for_company_id FROM handled_massage h WHERE h.employee_id = :id)"
                    + " ORDER BY o.id",
                    Map.of("id", row.id()))));
        }
        return user;
    }

    private Shift shift(ShiftRow row) {
        return cached(shifts, row.id(), () -> {
            Shift shift = new Shift();
            shift.setId(row.id());
            shift.setStartTime(row.start());
            shift.setEndTime(row.end());
            Room room = room(row.roomId());
            shift.setRoom(room);
            shift.setBranchOffice(room.getBranchOffice());
            shift.setAssignedEmployee(row.employeeId() == null ? null : (Employee) user(row.employeeId()));
            return shift;
        });
    }

    private Reservation reservation(ReservationRow row) {
        return cached(reservations, row.id(), () -> {
            Reservation reservation = new Reservation();
            reservation.setId(row.id());
            reservation.setStatus(Status.valueOf(row.status().toUpperCase()));
            reservation.setCustomer(user(row.customerId()));
            reservation.setShift(shift(row.shiftId()));
            reservation.setMassage(offer(row.offerId()));
            return reservation;
        });
    }

    private NoteFromVisit note(NoteRow row) {
        return cached(notes, row.id(), () -> {
            NoteFromVisit note = new NoteFromVisit();
            note.setId(row.id());
            note.setContent(row.content());
            note.setDateOfCreation(row.createdOn());
            note.setReservation(reservation(row.reservationId()));
            return note;
        });
    }

    private Review review(ReviewRow row) {
        return cached(reviews, row.id(), () -> {
            Review review = new Review();
            review.setId(row.id());
            review.setRating(row.rating());
            review.setComment(row.comment());
            review.setDateOfCreation(row.createdOn());
            review.setReservation(reservation(row.reservationId()));
            return review;
        });
    }

    // ------------------------------------------------------------------

    private <R, T> List<T> load(String sql, Map<String, ?> params, RowMapper<R> rowMapper, Function<R, T> builder) {
        List<R> rows = jdbc.query(sql, params, rowMapper);
        return rows.stream().map(builder).toList();
    }

    private static <T> T byId(Map<Long, T> cache, Long id, java.util.function.Supplier<List<T>> query) {
        if (id == null) {
            return null;
        }
        T cachedValue = cache.get(id);
        if (cachedValue != null) {
            return cachedValue;
        }
        List<T> result = query.get();
        return result.isEmpty() ? null : result.get(0);
    }

    private static <T> T cached(Map<Long, T> cache, long id, java.util.function.Supplier<T> factory) {
        T existing = cache.get(id);
        if (existing != null) {
            return existing;
        }
        T created = factory.get();
        cache.put(id, created);
        return created;
    }
}
