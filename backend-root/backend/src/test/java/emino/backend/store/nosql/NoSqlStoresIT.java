package emino.backend.store.nosql;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.Date;
import java.util.List;
import java.util.Set;

import org.bson.Document;
import org.bson.types.Decimal128;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.data.mongodb.MongoTransactionManager;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.SimpleMongoClientDatabaseFactory;
import org.springframework.transaction.support.TransactionTemplate;

import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoClients;

import emino.backend.models.Admin;
import emino.backend.models.BranchOffice;
import emino.backend.models.Company;
import emino.backend.models.CompanyOpenTime;
import emino.backend.models.Employee;
import emino.backend.models.Massage;
import emino.backend.models.MassageForCompany;
import emino.backend.models.MassageForSymptom;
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
 * Test integracyjny store'ów NoSQL na prawdziwym MongoDB (replica set – do testu transakcji).
 * <p>
 * Uruchamiany tylko z ustawionym {@code MONGODB_TEST_URI}; tworzy własną bazę
 * {@code masaze_it} i usuwa ją po zakończeniu. Nie uruchamiać na bazie z danymi.
 * <pre>
 * docker run -d --name mongo-it -p 27018:27017 mongo:7 --replSet rs0
 * docker exec mongo-it mongosh --eval 'rs.initiate({_id:"rs0",members:[{_id:0,host:"localhost:27017"}]})'
 * MONGODB_TEST_URI='mongodb://localhost:27018/?directConnection=true' mvn test -Dtest=NoSqlStoresIT
 * </pre>
 */
@EnabledIfEnvironmentVariable(named = "MONGODB_TEST_URI", matches = ".+")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class NoSqlStoresIT {

    private static final String DATABASE = "masaze_it";
    /** ObjectId nadany przez sterownik (nie w formacie aplikacji) – jak w istniejących rezerwacjach. */
    private static final ObjectId FOREIGN_RESERVATION_ID = new ObjectId("6aff66c38e5bdfc92be3a02a");

    private MongoClient client;
    private MongoTemplate mongo;
    private TransactionTemplate transactions;

    private NoSqlCompanyStore companies;
    private NoSqlBranchOfficeStore branches;
    private NoSqlCompanyOpenTimeStore openTimes;
    private NoSqlRoomStore rooms;
    private NoSqlUserStore users;
    private NoSqlAdminStore admins;
    private NoSqlEmployeeStore employees;
    private NoSqlMassageStore massages;
    private NoSqlSymptomStore symptoms;
    private NoSqlMassageForSymptomStore recommendations;
    private NoSqlMassageForCompanyStore offers;
    private NoSqlShiftStore shifts;
    private NoSqlReservationStore reservations;
    private NoSqlNoteFromVisitStore notes;
    private NoSqlReviewStore reviews;

    @BeforeAll
    void connect() {
        client = MongoClients.create(System.getenv("MONGODB_TEST_URI"));
        SimpleMongoClientDatabaseFactory factory = new SimpleMongoClientDatabaseFactory(client, DATABASE);
        mongo = new MongoTemplate(factory);
        transactions = new TransactionTemplate(new MongoTransactionManager(factory));

        companies = new NoSqlCompanyStore(mongo);
        branches = new NoSqlBranchOfficeStore(mongo);
        openTimes = new NoSqlCompanyOpenTimeStore(mongo);
        rooms = new NoSqlRoomStore(mongo);
        NoSqlUserWriter writer = new NoSqlUserWriter(mongo);
        users = new NoSqlUserStore(mongo, writer);
        admins = new NoSqlAdminStore(mongo, writer);
        employees = new NoSqlEmployeeStore(mongo, writer);
        massages = new NoSqlMassageStore(mongo);
        symptoms = new NoSqlSymptomStore(mongo);
        recommendations = new NoSqlMassageForSymptomStore(mongo);
        offers = new NoSqlMassageForCompanyStore(mongo);
        shifts = new NoSqlShiftStore(mongo);
        reservations = new NoSqlReservationStore(mongo);
        notes = new NoSqlNoteFromVisitStore(mongo);
        reviews = new NoSqlReviewStore(mongo);
    }

    @AfterAll
    void dropDatabase() {
        client.getDatabase(DATABASE).drop();
        client.close();
    }

    @BeforeEach
    void seed() {
        client.getDatabase(DATABASE).drop();
        for (String collection : List.of("companies", "users", "offers", "shifts", "reservations", "massages", "symptoms")) {
            mongo.createCollection(collection);
        }
        mongo.insert(List.of(
                new Document("_id", id("65000000", 1)).append("name", "Ból pleców"),
                new Document("_id", id("65000000", 2)).append("name", "Stres")), "symptoms");
        mongo.insert(List.of(
                new Document("_id", id("65100000", 1)).append("name", "Masaż klasyczny").append("symptoms", List.of(
                        new Document("symptomId", id("65000000", 1)).append("symptomName", "Ból pleców").append("effectivenessScore", 8))),
                new Document("_id", id("65100000", 2)).append("name", "Masaż relaksacyjny").append("symptoms", List.of(
                        new Document("symptomId", id("65000000", 1)).append("symptomName", "Ból pleców").append("effectivenessScore", 5),
                        new Document("symptomId", id("65000000", 2)).append("symptomName", "Stres").append("effectivenessScore", 9)))),
                "massages");
        mongo.insert(new Document("_id", id("65200000", 1)).append("name", "Relax").append("city", "Białystok")
                .append("branchOffices", List.of(new Document("_id", id("65210000", 1)).append("name", "Relax Centrum")
                        .append("address", new Document("street", "Lipowa 10").append("city", "Białystok").append("postalCode", "15-424"))
                        .append("openingHours", List.of(
                                new Document("dayOfWeek", 1).append("openTime", "08:00").append("closeTime", "20:00"),
                                new Document("dayOfWeek", 2).append("openTime", "08:00").append("closeTime", "20:00")))
                        .append("rooms", List.of(new Document("_id", id("65220000", 1)).append("roomNumber", "101"))))),
                "companies");
        mongo.insert(List.of(
                offer(1, 1, "Masaż klasyczny", "150.00"),
                offer(2, 2, "Masaż relaksacyjny", "180.00")), "offers");
        mongo.insert(List.of(
                new Document("_id", id("65400000", 1)).append("email", "anna@example.com").append("passwordHash", "$2a$10$x")
                        .append("name", "Anna").append("surname", "Kowalska").append("dateOfBirth", utc(1995, 4, 12, 0))
                        .append("role", "client"),
                new Document("_id", id("65400000", 2)).append("email", "jan@relax.pl").append("passwordHash", "$2a$10$x")
                        .append("name", "Jan").append("surname", "Nowak").append("dateOfBirth", utc(1988, 9, 30, 0))
                        .append("role", "employee").append("employee", new Document("companyId", id("65200000", 1))
                                .append("branchOfficeId", id("65210000", 1)).append("phoneNumber", "600100200")
                                .append("handledOfferIds", List.of(id("65300000", 1)))),
                new Document("_id", id("65400000", 3)).append("email", "ewa@relax.pl").append("passwordHash", "$2a$10$x")
                        .append("name", "Ewa").append("surname", "Wiśniewska").append("dateOfBirth", utc(1990, 1, 1, 0))
                        .append("role", "admin").append("admin", new Document("companyId", id("65200000", 1)))), "users");
        mongo.insert(new Document("_id", id("65500000", 1)).append("employeeId", id("65400000", 2)).append("employeeName", "Jan Nowak")
                .append("companyId", id("65200000", 1)).append("branchOfficeId", id("65210000", 1)).append("roomId", id("65220000", 1))
                .append("startTime", utc(2026, 11, 24, 10)).append("endTime", utc(2026, 11, 24, 11)), "shifts");
        mongo.insert(new Document("_id", FOREIGN_RESERVATION_ID).append("customerId", id("65400000", 1))
                .append("shiftId", id("65500000", 1)).append("employeeId", id("65400000", 2)).append("offerId", id("65300000", 1))
                .append("massage", new Document("massageId", id("65100000", 1)).append("name", "Masaż klasyczny")
                        .append("priceAtBooking", new Decimal128(new BigDecimal("150.00"))))
                .append("status", "confirmed").append("createdAt", utc(2026, 11, 18, 12))
                .append("notes", List.of(new Document("content", "Napięcie w odcinku lędźwiowym").append("dateOfCreation", utc(2026, 11, 24, 10))))
                .append("review", new Document("rating", 5).append("comment", "Świetny masaż").append("dateOfCreation", utc(2026, 11, 24, 18))),
                "reservations");
    }

    // ------------------------------------------------------------------

    @Test
    void mapsObjectIdsToNumericIds() {
        assertThat(MongoIds.toLong(id("65200000", 2))).isEqualTo(2L);
        assertThat(MongoIds.of(MongoIds.Kind.COMPANY, 2)).isEqualTo(id("65200000", 2));

        long foreign = MongoIds.toLong(FOREIGN_RESERVATION_ID);
        assertThat(foreign).isGreaterThanOrEqualTo(MongoIds.GENERATED_LIMIT).isLessThan(1L << 53);
        assertThat(reservations.findById(foreign)).isPresent();
    }

    @Test
    void readsCompanyWithEmbeddedBranchesRoomsAndOpeningHours() {
        Company company = companies.findById(1L).orElseThrow();
        assertThat(company.getName()).isEqualTo("Relax");
        assertThat(companies.findByCity("białystok")).extracting(Company::getId).containsExactly(1L);
        assertThat(companies.findByNameAndCity("Relax", "Białystok")).isPresent();

        BranchOffice branch = branches.findById(1L).orElseThrow();
        assertThat(branch.getAddress()).isEqualTo("Lipowa 10");
        assertThat(branch.getCompany().getId()).isEqualTo(1L);
        assertThat(branches.findByCompanyId(1L)).hasSize(1);

        Room room = rooms.findByBranchOfficeIdAndRoomNumber(1L, "101").orElseThrow();
        assertThat(room.getBranchOffice().getId()).isEqualTo(1L);

        CompanyOpenTime hours = openTimes.findByBranchOfficeId(1L).orElseThrow();
        assertThat(hours.getOpenTime()).isEqualTo(LocalTime.of(8, 0));
        assertThat(hours.getCloseTime()).isEqualTo(LocalTime.of(20, 0));
    }

    @Test
    void readsPolymorphicUsers() {
        assertThat(users.findByEmail("JAN@relax.pl")).get().isInstanceOf(Employee.class);
        assertThat(users.findById(1L)).get().extracting(User::getRole).isEqualTo(UserRole.USER);
        assertThat(users.findById(1L).orElseThrow().getDateOfBirth()).isEqualTo(LocalDate.of(1995, 4, 12));

        Employee employee = employees.findById(2L).orElseThrow();
        assertThat(employee.getCompany().getId()).isEqualTo(1L);
        assertThat(employee.getBranchOffice().getId()).isEqualTo(1L);
        assertThat(employee.getMassagesToHandle()).extracting(MassageForCompany::getId).containsExactly(1L);
        assertThat(employees.findByMassageId(1L)).extracting(Employee::getId).containsExactly(2L);
        assertThat(employees.findById(1L)).isEmpty();

        Admin admin = admins.findByEmail("ewa@relax.pl").orElseThrow();
        assertThat(admins.findByCompany(admin.getCompany())).hasSize(1);
    }

    @Test
    void readsCatalogOffersAndRecommendations() {
        assertThat(massages.findBySymptom(symptoms.findById(2L).orElseThrow()))
                .extracting(Massage::getName).containsExactly("Masaż relaksacyjny");
        assertThat(symptoms.findByMassage(massages.findById(2L).orElseThrow())).hasSize(2);

        assertThat(offers.findByCompanyCity("Białystok")).hasSize(2);
        assertThat(offers.findByEmployeeId(2L)).extracting(MassageForCompany::getPrice).containsExactly(150);

        List<MassageForSymptom> backPain = recommendations.findBySymptomId(1L);
        assertThat(backPain).extracting(MassageForSymptom::getEffectivenessScore).containsExactly(8.0, 5.0);
        assertThat(backPain.get(0).getMassage().getMassagesForCompany()).hasSize(1);
    }

    @Test
    void readsShiftsReservationsAndEmbeddedNotesAndReviews() {
        LocalDateTime from = LocalDateTime.of(2026, 11, 24, 0, 0);
        LocalDateTime to = from.plusDays(1);
        Shift shift = shifts.findByBranchOfficeIdAndStartTimeBetween(1L, from, to).get(0);
        assertThat(shift.getStartTime()).isEqualTo(LocalDateTime.of(2026, 11, 24, 10, 0));
        assertThat(shift.getAssignedEmployee().getName()).isEqualTo("Jan");
        assertThat(shifts.existsByAssignedEmployeeIdAndStartTimeLessThanAndEndTimeGreaterThan(2L,
                LocalDateTime.of(2026, 11, 24, 10, 30), LocalDateTime.of(2026, 11, 24, 9, 30))).isTrue();
        assertThat(shifts.existsByRoomIdAndStartTime(1L, LocalDateTime.of(2026, 11, 24, 10, 0))).isTrue();

        Reservation reservation = reservations.findByShiftId(1L).orElseThrow();
        assertThat(reservation.getStatus()).isEqualTo(Status.RESERVED);
        assertThat(reservations.findByShiftBranchOfficeCompanyId(1L)).hasSize(1);
        assertThat(reservations.findByShiftAssignedEmployeeId(2L)).hasSize(1);
        assertThat(reservations.findByStatusAndShiftId(Status.RESERVED, 1L)).isPresent();
        assertThat(reservations.findByStatusAndShiftId(Status.CANCELLED, 1L)).isEmpty();

        NoteFromVisit note = notes.findByReservationId(reservation.getId()).orElseThrow();
        assertThat(note.getId()).isEqualTo(reservation.getId());
        assertThat(notes.findByReservationCustomerId(1L)).hasSize(1);
        assertThat(notes.findByDateOfCreation(LocalDate.of(2026, 11, 24))).hasSize(1);

        Review review = reviews.findByReservationShiftBranchOfficeId(1L).get(0);
        assertThat(review.getRating()).isEqualTo(5);
        assertThat(reviews.existsByReservationId(reservation.getId())).isTrue();
    }

    @Test
    void writesFullBookingFlow() {
        Company company = companies.save(Company.builder().name("Vita").city("Warszawa").build());
        assertThat(company.getId()).isEqualTo(2L);

        BranchOffice branch = branches.save(BranchOffice.builder().name("Vita Mokotów").city("Warszawa")
                .address("Puławska 120").company(company).build());
        assertThat(branch.getId()).isEqualTo(2L);
        openTimes.save(CompanyOpenTime.builder().branchOffice(branch).openTime(LocalTime.of(9, 0)).closeTime(LocalTime.of(21, 0)).build());
        Room room = rooms.save(Room.builder().roomNumber("A1").branchOffice(branch).build());
        assertThat(room.getId()).isEqualTo(2L);
        assertThat(openTimes.findByBranchOfficeId(branch.getId()).orElseThrow().getCloseTime()).isEqualTo(LocalTime.of(21, 0));

        Massage massage = massages.findById(1L).orElseThrow();
        MassageForCompany offer = offers.save(MassageForCompany.builder().company(company).massage(massage).price(200).build());
        Document offerDoc = mongo.findById(MongoIds.of(MongoIds.Kind.OFFER, offer.getId()), Document.class, "offers");
        assertThat(offerDoc.getString("massageName")).isEqualTo("Masaż klasyczny");
        assertThat(offerDoc.get("price")).isEqualTo(new Decimal128(new BigDecimal("200.00")));

        Employee employee = Employee.emplBuilder().name("Marta").surname("Lis").email("marta@vita.pl").password("$2a$10$x")
                .dateOfBirth(LocalDate.of(1992, 2, 2)).role(UserRole.EMPLOYEE).company(company).branchOffice(branch)
                .phoneNumber("601300400").build();
        employee.setMassagesToHandle(Set.of(offer));
        employees.save(employee);
        assertThat(employees.findByCompany(company)).extracting(Employee::getEmail).containsExactly("marta@vita.pl");

        Shift shift = shifts.save(Shift.builder().room(room).assignedEmployee(employee)
                .startTime(LocalDateTime.of(2026, 12, 1, 14, 0)).endTime(LocalDateTime.of(2026, 12, 1, 15, 0)).build());
        Document shiftDoc = mongo.findById(MongoIds.of(MongoIds.Kind.SHIFT, shift.getId()), Document.class, "shifts");
        assertThat(shiftDoc.getString("employeeName")).isEqualTo("Marta Lis");
        assertThat(shiftDoc.getObjectId("branchOfficeId")).isEqualTo(MongoIds.of(MongoIds.Kind.BRANCH_OFFICE, 2));

        User customer = users.findById(1L).orElseThrow();
        Reservation reservation = reservations.save(Reservation.builder().customer(customer).shift(shift)
                .massage(offer).status(Status.RESERVED).build());
        assertThat(reservation.getId()).isEqualTo(1L);
        Document reservationDoc = mongo.findById(MongoIds.of(MongoIds.Kind.RESERVATION, 1), Document.class, "reservations");
        assertThat(reservationDoc.getString("status")).isEqualTo("confirmed");
        assertThat(reservationDoc.get("massage", Document.class).get("priceAtBooking")).isEqualTo(offerDoc.get("price"));

        notes.save(NoteFromVisit.builder().reservation(reservation).content("Pierwsza wizyta").dateOfCreation(LocalDate.now()).build());
        NoteFromVisit note = notes.findByReservationId(reservation.getId()).orElseThrow();
        note.setContent("Poprawiona treść");
        notes.save(note);
        assertThat(notes.findById(reservation.getId()).orElseThrow().getContent()).isEqualTo("Poprawiona treść");

        reviews.save(Review.builder().reservation(reservation).rating(4).comment("OK").dateOfCreation(LocalDate.now()).build());
        assertThat(reviews.findByReservationId(reservation.getId()).orElseThrow().getRating()).isEqualTo(4);

        reservation.setStatus(Status.CANCELLED);
        reservations.save(reservation);
        assertThat(reservations.findById(reservation.getId()).orElseThrow().getStatus()).isEqualTo(Status.CANCELLED);

        // Kopie danych w innych dokumentach podążają za zmianą
        employee.setName("Martyna");
        employees.save(employee);
        assertThat(mongo.findById(shiftDoc.getObjectId("_id"), Document.class, "shifts").getString("employeeName"))
                .isEqualTo("Martyna Lis");
        Symptom symptom = symptoms.findById(1L).orElseThrow();
        symptom.setName("Ból kręgosłupa");
        symptoms.save(symptom);
        assertThat(recommendations.findBySymptomId(1L)).isNotEmpty();
        assertThat(mongo.findById(MongoIds.of(MongoIds.Kind.MASSAGE, 1), Document.class, "massages").toJson())
                .contains("Ból kręgosłupa");
    }

    @Test
    void deletesEmbeddedObjects() {
        notes.deleteById(MongoIds.toLong(FOREIGN_RESERVATION_ID));
        reviews.deleteById(MongoIds.toLong(FOREIGN_RESERVATION_ID));
        assertThat(notes.findAll()).isEmpty();
        assertThat(reviews.findAll()).isEmpty();

        rooms.deleteById(1L);
        assertThat(rooms.findAll()).isEmpty();
        openTimes.deleteById(1L);
        assertThat(openTimes.existsById(1L)).isFalse();

        // Oddział i oferta mają rezerwację – usunięcie jest odrzucane, dopóki rezerwacja istnieje
        assertThatThrownBy(() -> branches.deleteById(1L)).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> offers.deleteById(1L)).isInstanceOf(IllegalStateException.class);
        reservations.deleteById(MongoIds.toLong(FOREIGN_RESERVATION_ID));

        branches.deleteById(1L);
        assertThat(branches.findAll()).isEmpty();
        assertThat(shifts.findAll()).isEmpty();

        recommendations.deleteBySymptomId(1L);
        assertThat(massages.findBySymptom(symptoms.findById(1L).orElseThrow())).isEmpty();

        offers.deleteById(1L);
        assertThat(employees.findById(2L).orElseThrow().getMassagesToHandle()).isEmpty();
    }

    @Test
    void deletingEmployeeClearsReferencesInShiftsAndReservations() {
        employees.deleteById(2L);

        assertThat(employees.findById(2L)).isEmpty();
        Document shift = mongo.findById(id("65500000", 1), Document.class, "shifts");
        assertThat(shift.get("employeeId")).isNull();
        assertThat(shift.get("employeeName")).isNull();
        Document reservation = mongo.findById(FOREIGN_RESERVATION_ID, Document.class, "reservations");
        assertThat(reservation.get("employeeId")).isNull();
        assertThat(shifts.findByAssignedEmployeeIdAndStartTimeBetween(2L,
                LocalDateTime.of(2026, 1, 1, 0, 0), LocalDateTime.of(2027, 1, 1, 0, 0))).isEmpty();
    }

    @Test
    void rejectsMassageDeletionWhileOffersExist() {
        assertThatThrownBy(() -> massages.deleteById(1L)).isInstanceOf(IllegalStateException.class);
        assertThat(massages.findById(1L)).isPresent();
    }

    @Test
    void rejectsCompanyDeletionWithStaffOrReservations() {
        assertThatThrownBy(() -> companies.deleteById(1L)).isInstanceOf(IllegalStateException.class);
        assertThat(companies.findById(1L)).isPresent();
        assertThat(shifts.findAll()).hasSize(1);

        employees.deleteById(2L);
        admins.deleteById(3L);
        // Pozostała rezerwacja zmiany tej firmy
        assertThatThrownBy(() -> companies.deleteById(1L)).isInstanceOf(IllegalStateException.class);
        assertThat(companies.findById(1L)).isPresent();
    }


    @Test
    void uniqueIndexRejectsSecondActiveReservationOfShift() {
        // Ten sam indeks, który trzeba utworzyć w Atlasie (patrz README)
        mongo.getCollection("reservations").createIndex(new Document("shiftId", 1),
                new com.mongodb.client.model.IndexOptions().unique(true).name("reservation_one_active_per_shift")
                        .partialFilterExpression(new Document("status", new Document("$in", List.of("pending", "confirmed")))));
        Reservation second = Reservation.builder().customer(users.findById(1L).orElseThrow())
                .shift(shifts.findById(1L).orElseThrow()).massage(offers.findById(1L).orElseThrow())
                .status(Status.RESERVED).build();

        assertThatThrownBy(() -> reservations.save(second))
                .isInstanceOf(org.springframework.dao.DataIntegrityViolationException.class)
                .satisfies(ex -> assertThat(new emino.backend.exception.GlobalExceptionHandler()
                        .handleDataIntegrityViolation((org.springframework.dao.DataIntegrityViolationException) ex)
                        .getBody().getBody().getDetail())
                        .isEqualTo("Dana wizyta już została zarezerwowana"));
    }

    @Test
    void rejectsSecondNoteForTheSameReservation() {
        Reservation reservation = reservations.findById(MongoIds.toLong(FOREIGN_RESERVATION_ID)).orElseThrow();
        NoteFromVisit second = NoteFromVisit.builder().reservation(reservation).content("Druga")
                .dateOfCreation(LocalDate.now()).build();

        assertThatThrownBy(() -> notes.save(second)).isInstanceOf(IllegalStateException.class);

        Document stored = mongo.findById(FOREIGN_RESERVATION_ID, Document.class, "reservations");
        assertThat(stored.getList("notes", Document.class)).hasSize(1);
    }

    @Test
    void movingRoomUpdatesBranchAndCompanyOfItsShifts() {
        Company other = companies.save(Company.builder().name("Inna").city("Gdańsk").build());
        BranchOffice branch = branches.save(BranchOffice.builder().name("Inna Centrala").city("Gdańsk")
                .address("Długa 1").company(other).build());
        Room room = rooms.findById(1L).orElseThrow();
        room.setBranchOffice(branch);
        rooms.save(room);

        Document shift = mongo.findById(id("65500000", 1), Document.class, "shifts");
        assertThat(shift.getObjectId("branchOfficeId")).isEqualTo(MongoIds.of(MongoIds.Kind.BRANCH_OFFICE, branch.getId()));
        assertThat(shift.getObjectId("companyId")).isEqualTo(MongoIds.of(MongoIds.Kind.COMPANY, other.getId()));
        assertThat(shifts.findByBranchOfficeCompanyIdAndStartTimeBetween(other.getId(),
                LocalDateTime.of(2026, 1, 1, 0, 0), LocalDateTime.of(2027, 1, 1, 0, 0))).hasSize(1);
    }

    @Test
    void deletingCompanyRemovesItsOffersAndShifts() {
        employees.deleteById(2L);
        admins.deleteById(3L);
        reservations.deleteById(MongoIds.toLong(FOREIGN_RESERVATION_ID));

        companies.deleteById(1L);

        assertThat(companies.findAll()).isEmpty();
        assertThat(offers.findAll()).isEmpty();
        assertThat(shifts.findAll()).isEmpty();
    }

    @Test
    void rollsBackMultiDocumentTransaction() {
        transactions.executeWithoutResult(status -> {
            companies.save(Company.builder().name("Wycofana").city("Gdańsk").build());
            symptoms.save(Symptom.builder().name("Wycofany").build());
            status.setRollbackOnly();
        });
        assertThat(companies.findByCity("Gdańsk")).isEmpty();
        assertThat(symptoms.findByName("Wycofany")).isEmpty();
    }

    // ------------------------------------------------------------------

    private static ObjectId id(String prefix, long number) {
        return new ObjectId(prefix + String.format("%016x", number));
    }

    private static Date utc(int year, int month, int day, int hour) {
        return Date.from(LocalDateTime.of(year, month, day, hour, 0).toInstant(ZoneOffset.UTC));
    }

    private static Document offer(long id, long massageId, String massageName, String price) {
        return new Document("_id", id("65300000", id)).append("companyId", id("65200000", 1))
                .append("massageId", id("65100000", massageId)).append("massageName", massageName)
                .append("price", new Decimal128(new BigDecimal(price))).append("durationMinutes", 55);
    }
}
