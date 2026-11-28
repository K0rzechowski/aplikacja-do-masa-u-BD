package emino.backend.store.nosql;

import static emino.backend.store.nosql.NoSqlValues.creationDate;

import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import org.bson.Document;
import org.bson.types.ObjectId;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Component;

import emino.backend.models.Review;
import emino.backend.store.ReviewStore;
import emino.backend.store.nosql.MongoIds.Kind;

/**
 * Opinia jest poddokumentem rezerwacji (reservations.review {rating, comment, dateOfCreation}) –
 * jedna na rezerwację, więc identyfikator opinii = identyfikator rezerwacji.
 */
@Component
public class NoSqlReviewStore extends NoSqlStoreSupport implements ReviewStore {

    private static final Criteria HAS_REVIEW = Criteria.where("review").exists(true);
    private static final Comparator<Review> NEWEST_FIRST = Comparator
            .comparing(Review::getDateOfCreation, Comparator.nullsLast(Comparator.reverseOrder()))
            .thenComparing(Review::getId, Comparator.reverseOrder());

    public NoSqlReviewStore(MongoTemplate mongo) {
        super(mongo);
    }

    @Override
    public <S extends Review> S save(S review) {
        Long reservationId = review.getId() != null ? review.getId() : review.getReservation().getId();
        ObjectId id = oid(Kind.RESERVATION, reservationId);
        boolean exists = exists(Kind.RESERVATION, query(Criteria.where(ID).is(id).and("review").exists(true)));
        Update update = exists
                ? new Update().set("review.rating", review.getRating()).set("review.comment", review.getComment())
                : new Update().set("review", new Document()
                        .append("rating", review.getRating())
                        .append("comment", review.getComment())
                        .append("dateOfCreation", creationDate(review.getDateOfCreation())));
        updateFirst(Kind.RESERVATION, byId(id), update);
        review.setId(reservationId);
        return review;
    }

    @Override
    public Optional<Review> findById(Long id) {
        return findByReservationId(id);
    }

    @Override
    public List<Review> findAll() {
        return find(HAS_REVIEW);
    }

    @Override
    public boolean existsById(Long id) {
        return existsByReservationId(id);
    }

    @Override
    public void delete(Review review) {
        deleteById(review.getId());
    }

    @Override
    public void deleteById(Long id) {
        updateFirst(Kind.RESERVATION, byId(oid(Kind.RESERVATION, id)), new Update().unset("review"));
    }

    @Override
    public Optional<Review> findByReservationId(Long reservationId) {
        return first(find(Criteria.where(ID).is(existingOid(Kind.RESERVATION, reservationId)).and("review").exists(true)));
    }

    @Override
    public List<Review> findByReservationShiftBranchOfficeId(Long branchOfficeId) {
        List<ObjectId> shiftIds = mongo.find(
                query(Criteria.where("branchOfficeId").is(oid(Kind.BRANCH_OFFICE, branchOfficeId))),
                Document.class, Kind.SHIFT.collection()).stream().map(doc -> doc.getObjectId(ID)).toList();
        if (shiftIds.isEmpty()) {
            return List.of();
        }
        return find(in("shiftId", shiftIds).and("review").exists(true));
    }

    @Override
    public boolean existsByReservationId(Long reservationId) {
        return exists(Kind.RESERVATION, query(
                Criteria.where(ID).is(oid(Kind.RESERVATION, reservationId)).and("review").exists(true)));
    }

    private List<Review> find(Criteria criteria) {
        NoSqlEntityLoader loader = loader();
        return loader.documents(Kind.RESERVATION, query(criteria)).stream()
                .map(loader::review)
                .filter(Objects::nonNull)
                .sorted(NEWEST_FIRST)
                .toList();
    }
}
