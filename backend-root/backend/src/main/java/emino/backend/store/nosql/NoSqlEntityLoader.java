package emino.backend.store.nosql;

import static emino.backend.store.nosql.MongoIds.toLong;
import static emino.backend.store.nosql.NoSqlStoreSupport.ID;
import static emino.backend.store.nosql.NoSqlValues.embedded;
import static emino.backend.store.nosql.NoSqlValues.roleFromDb;
import static emino.backend.store.nosql.NoSqlValues.statusFromDb;
import static emino.backend.store.nosql.NoSqlValues.toBigDecimal;
import static emino.backend.store.nosql.NoSqlValues.toLocalDate;
import static emino.backend.store.nosql.NoSqlValues.toLocalDateTime;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import org.bson.Document;
import org.bson.types.ObjectId;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;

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
import emino.backend.models.Symptom;
import emino.backend.models.User;
import emino.backend.models.UserRole;
import emino.backend.store.nosql.MongoIds.Kind;

/**
 * Składa obiekty encji z dokumentów MongoDB.
 * <p>
 * Instancja żyje przez jedno wywołanie store'a: dokumenty powiązane (firma, pracownik, oferta...)
 * są pobierane raz i współdzielone, dzięki czemu graf obiektów wygląda tak samo jak w JPA.
 * Wczytanie firmy rejestruje od razu jej osadzone oddziały i sale – nie wymagają osobnych zapytań.
 */
final class NoSqlEntityLoader {

    private final MongoTemplate mongo;

    private final Map<ObjectId, Company> companies = new HashMap<>();
    private final Map<ObjectId, BranchOffice> branches = new HashMap<>();
    private final Map<ObjectId, Document> branchDocuments = new HashMap<>();
    private final Map<ObjectId, Room> rooms = new HashMap<>();
    private final Map<ObjectId, Massage> massages = new HashMap<>();
    private final Map<ObjectId, Symptom> symptoms = new HashMap<>();
    private final Map<ObjectId, MassageForCompany> offers = new HashMap<>();
    private final Map<ObjectId, User> users = new HashMap<>();
    private final Map<ObjectId, Shift> shifts = new HashMap<>();
    private final Map<ObjectId, Reservation> reservations = new HashMap<>();

    NoSqlEntityLoader(MongoTemplate mongo) {
        this.mongo = mongo;
    }

    // ------------------------------------------------------------------
    // Zapytania
    // ------------------------------------------------------------------

    List<Document> documents(Kind kind, Query query) {
        return mongo.find(query, Document.class, kind.collection());
    }

    List<Company> companies(Query query) {
        return load(Kind.COMPANY, query, this::company);
    }

    List<Massage> massages(Query query) {
        return load(Kind.MASSAGE, query, this::massage);
    }

    List<Symptom> symptoms(Query query) {
        return load(Kind.SYMPTOM, query, this::symptom);
    }

    List<MassageForCompany> offers(Query query) {
        return load(Kind.OFFER, query, this::offer);
    }

    List<User> users(Query query) {
        return load(Kind.USER, query, this::user);
    }

    List<Shift> shifts(Query query) {
        return load(Kind.SHIFT, query, this::shift);
    }

    List<Reservation> reservations(Query query) {
        return load(Kind.RESERVATION, query, this::reservation);
    }

    /** Oddziały z firm pasujących do zapytania (w kolejności firm i oddziałów w dokumencie). */
    List<BranchOffice> branchOffices(Query companyQuery) {
        return documents(Kind.COMPANY, companyQuery).stream()
                .peek(this::company)
                .flatMap(doc -> embedded(doc, "branchOffices").stream())
                .map(branch -> branches.get(branch.getObjectId(ID)))
                .toList();
    }

    /** Sale z firm pasujących do zapytania. */
    List<Room> rooms(Query companyQuery) {
        return documents(Kind.COMPANY, companyQuery).stream()
                .peek(this::company)
                .flatMap(doc -> embedded(doc, "branchOffices").stream())
                .flatMap(branch -> embedded(branch, "rooms").stream())
                .map(room -> rooms.get(room.getObjectId(ID)))
                .toList();
    }

    // ------------------------------------------------------------------
    // Pojedyncze obiekty po ObjectId (z cache)
    // ------------------------------------------------------------------

    Company company(ObjectId id) {
        return byId(companies, id, () -> first(companies(byIdQuery(id))));
    }

    BranchOffice branchOffice(ObjectId id) {
        return byId(branches, id, () -> {
            companies(new Query(Criteria.where("branchOffices._id").is(id)));
            return branches.get(id);
        });
    }

    /** Osadzony dokument oddziału (godziny otwarcia, adres z kodem pocztowym). */
    Document branchDocument(ObjectId id) {
        branchOffice(id);
        return branchDocuments.get(id);
    }

    Room room(ObjectId id) {
        return byId(rooms, id, () -> {
            companies(new Query(Criteria.where("branchOffices.rooms._id").is(id)));
            return rooms.get(id);
        });
    }

    Massage massage(ObjectId id) {
        return byId(massages, id, () -> first(massages(byIdQuery(id))));
    }

    Symptom symptom(ObjectId id) {
        return byId(symptoms, id, () -> first(symptoms(byIdQuery(id))));
    }

    MassageForCompany offer(ObjectId id) {
        return byId(offers, id, () -> first(offers(byIdQuery(id))));
    }

    User user(ObjectId id) {
        return byId(users, id, () -> first(users(byIdQuery(id))));
    }

    Shift shift(ObjectId id) {
        return byId(shifts, id, () -> first(shifts(byIdQuery(id))));
    }

    Reservation reservation(ObjectId id) {
        return byId(reservations, id, () -> first(reservations(byIdQuery(id))));
    }

    // ------------------------------------------------------------------
    // Budowanie obiektów z dokumentów
    // ------------------------------------------------------------------

    Company company(Document doc) {
        ObjectId id = doc.getObjectId(ID);
        Company existing = companies.get(id);
        if (existing != null) {
            return existing;
        }
        Company company = new Company();
        company.setId(toLong(id));
        company.setName(doc.getString("name"));
        company.setCity(doc.getString("city"));
        companies.put(id, company);

        for (Document branchDoc : embedded(doc, "branchOffices")) {
            ObjectId branchId = branchDoc.getObjectId(ID);
            Document address = branchDoc.get("address", Document.class);
            BranchOffice branch = new BranchOffice();
            branch.setId(toLong(branchId));
            branch.setName(branchDoc.getString("name"));
            branch.setAddress(address == null ? null : address.getString("street"));
            branch.setCity(address == null ? null : address.getString("city"));
            branch.setCompany(company);
            branches.put(branchId, branch);
            branchDocuments.put(branchId, branchDoc);

            for (Document roomDoc : embedded(branchDoc, "rooms")) {
                Room room = new Room();
                room.setId(toLong(roomDoc.getObjectId(ID)));
                room.setRoomNumber(roomDoc.getString("roomNumber"));
                room.setBranchOffice(branch);
                rooms.put(roomDoc.getObjectId(ID), room);
            }
        }
        return company;
    }

    Massage massage(Document doc) {
        return cached(massages, doc, () -> {
            Massage massage = new Massage();
            massage.setId(toLong(doc.getObjectId(ID)));
            massage.setName(doc.getString("name"));
            return massage;
        });
    }

    Symptom symptom(Document doc) {
        return cached(symptoms, doc, () -> {
            Symptom symptom = new Symptom();
            symptom.setId(toLong(doc.getObjectId(ID)));
            symptom.setName(doc.getString("name"));
            return symptom;
        });
    }

    MassageForCompany offer(Document doc) {
        return cached(offers, doc, () -> {
            MassageForCompany offer = new MassageForCompany();
            offer.setId(toLong(doc.getObjectId(ID)));
            BigDecimal price = toBigDecimal(doc.get("price"));
            offer.setPrice(price == null ? 0 : price.intValue());
            offer.setImageUrl(doc.getString("imageUrl"));
            offer.setCompany(company(doc.getObjectId("companyId")));
            offer.setMassage(massage(doc.getObjectId("massageId")));
            return offer;
        });
    }

    User user(Document doc) {
        ObjectId id = doc.getObjectId(ID);
        User existing = users.get(id);
        if (existing != null) {
            return existing;
        }
        UserRole role = roleFromDb(doc.getString("role"));
        Document roleData = null;
        User user = switch (role) {
            case ADMIN -> {
                roleData = doc.get("admin", Document.class);
                Admin admin = new Admin();
                admin.setCompany(roleData == null ? null : company(roleData.getObjectId("companyId")));
                yield admin;
            }
            case EMPLOYEE -> {
                roleData = doc.get("employee", Document.class);
                Employee employee = new Employee();
                if (roleData != null) {
                    BranchOffice branch = branchOffice(roleData.getObjectId("branchOfficeId"));
                    ObjectId companyId = roleData.getObjectId("companyId");
                    employee.setBranchOffice(branch);
                    employee.setCompany(companyId != null ? company(companyId) : branch == null ? null : branch.getCompany());
                    employee.setPhoneNumber(roleData.getString("phoneNumber"));
                }
                yield employee;
            }
            case USER -> new User();
        };
        user.setId(toLong(id));
        user.setEmail(doc.getString("email"));
        user.setPassword(doc.getString("passwordHash"));
        user.setName(doc.getString("name"));
        user.setSurname(doc.getString("surname"));
        user.setDateOfBirth(toLocalDate(doc.getDate("dateOfBirth")));
        user.setRole(role);
        users.put(id, user);

        if (user instanceof Employee employee) {
            List<ObjectId> handled = roleData == null ? List.of() : roleData.getList("handledOfferIds", ObjectId.class, List.of());
            employee.setMassagesToHandle(handled.isEmpty() ? new HashSet<>()
                    : new HashSet<>(offers(new Query(Criteria.where(ID).in(handled)).with(Sort.by(ID)))));
        }
        return user;
    }

    Shift shift(Document doc) {
        return cached(shifts, doc, () -> {
            Shift shift = new Shift();
            shift.setId(toLong(doc.getObjectId(ID)));
            shift.setStartTime(toLocalDateTime(doc.getDate("startTime")));
            shift.setEndTime(toLocalDateTime(doc.getDate("endTime")));
            Room room = room(doc.getObjectId("roomId"));
            shift.setRoom(room);
            BranchOffice branch = branchOffice(doc.getObjectId("branchOfficeId"));
            shift.setBranchOffice(branch != null ? branch : room == null ? null : room.getBranchOffice());
            ObjectId employeeId = doc.getObjectId("employeeId");
            shift.setAssignedEmployee(employeeId != null && user(employeeId) instanceof Employee employee ? employee : null);
            return shift;
        });
    }

    Reservation reservation(Document doc) {
        return cached(reservations, doc, () -> {
            Reservation reservation = new Reservation();
            reservation.setId(toLong(doc.getObjectId(ID)));
            reservation.setStatus(statusFromDb(doc.getString("status")));
            reservation.setCustomer(user(doc.getObjectId("customerId")));
            reservation.setShift(shift(doc.getObjectId("shiftId")));
            reservation.setMassage(offer(doc.getObjectId("offerId")));
            return reservation;
        });
    }

    /**
     * Notatka osadzona w rezerwacji (ostatnia z tablicy notes). Aplikacja zna jedną notatkę na
     * rezerwację, więc identyfikator notatki = identyfikator rezerwacji.
     */
    NoteFromVisit note(Document reservationDoc) {
        Document note = lastNote(reservationDoc);
        if (note == null) {
            return null;
        }
        return NoteFromVisit.builder()
                .id(toLong(reservationDoc.getObjectId(ID)))
                .content(note.getString("content"))
                .dateOfCreation(toLocalDate(note.getDate("dateOfCreation")))
                .reservation(reservation(reservationDoc))
                .build();
    }

    /** Opinia osadzona w rezerwacji; identyfikator opinii = identyfikator rezerwacji. */
    Review review(Document reservationDoc) {
        Document review = reservationDoc.get("review", Document.class);
        if (review == null) {
            return null;
        }
        Number rating = review.get("rating", Number.class);
        return Review.builder()
                .id(toLong(reservationDoc.getObjectId(ID)))
                .rating(rating == null ? null : rating.intValue())
                .comment(review.getString("comment"))
                .dateOfCreation(toLocalDate(review.getDate("dateOfCreation")))
                .reservation(reservation(reservationDoc))
                .build();
    }

    static Document lastNote(Document reservationDoc) {
        List<Document> notes = embedded(reservationDoc, "notes");
        return notes.isEmpty() ? null : notes.get(notes.size() - 1);
    }

    // ------------------------------------------------------------------

    private <T> List<T> load(Kind kind, Query query, Function<Document, T> builder) {
        // Najpierw cały wynik, dopiero potem rozwiązywanie referencji (kolejne zapytania)
        return documents(kind, query).stream().map(builder).toList();
    }

    private static Query byIdQuery(ObjectId id) {
        return new Query(Criteria.where(ID).is(id));
    }

    private static <T> T first(List<T> list) {
        return list.isEmpty() ? null : list.get(0);
    }

    private static <T> T byId(Map<ObjectId, T> cache, ObjectId id, java.util.function.Supplier<T> query) {
        if (id == null) {
            return null;
        }
        T cachedValue = cache.get(id);
        return cachedValue != null ? cachedValue : query.get();
    }

    private static <T> T cached(Map<ObjectId, T> cache, Document doc, java.util.function.Supplier<T> factory) {
        ObjectId id = doc.getObjectId(ID);
        T existing = cache.get(id);
        if (existing != null) {
            return existing;
        }
        T created = factory.get();
        cache.put(id, created);
        return created;
    }
}
