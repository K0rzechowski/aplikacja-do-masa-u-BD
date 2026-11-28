package emino.backend.store.objectrelational;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;

import emino.backend.models.Review;
import emino.backend.store.ReviewStore;

/** Wyzwalacz review_requires_completed pozwala ocenić tylko zakończoną wizytę. */
@Component
public class OrReviewStore extends OrStoreSupport implements ReviewStore {

    public OrReviewStore(NamedParameterJdbcTemplate objectRelationalJdbc) {
        super(objectRelationalJdbc);
    }

    @Override
    public <S extends Review> S save(S review) {
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("id", review.getId())
                .addValue("reservationId", review.getReservation().getId())
                .addValue("rating", review.getRating())
                .addValue("comment", review.getComment())
                .addValue("date", review.getDateOfCreation());
        if (review.getId() == null) {
            review.setId(insertReturningId("INSERT INTO review (reservation_id, rating, comment, date_of_creation)"
                    + " VALUES (:reservationId, :rating, :comment, " + OrNoteFromVisitStore.CREATED_AT + ") RETURNING id",
                    params));
        } else {
            update("UPDATE review SET rating = :rating, comment = :comment WHERE id = :id", params);
        }
        return review;
    }

    @Override
    public Optional<Review> findById(Long id) {
        return optional(loader().review(id));
    }

    @Override
    public List<Review> findAll() {
        return loader().reviews(" ORDER BY v.date_of_creation DESC", Map.of());
    }

    @Override
    public boolean existsById(Long id) {
        return exists("SELECT 1 FROM review WHERE id = :id", id(id));
    }

    @Override
    public void delete(Review review) {
        deleteById(review.getId());
    }

    @Override
    public void deleteById(Long id) {
        update("DELETE FROM review WHERE id = :id", id(id));
    }

    @Override
    public Optional<Review> findByReservationId(Long reservationId) {
        return first(loader().reviews(" WHERE v.reservation_id = :reservationId", Map.of("reservationId", reservationId)));
    }

    @Override
    public List<Review> findByReservationShiftBranchOfficeId(Long branchOfficeId) {
        return loader().reviews(" WHERE v.reservation_id IN (SELECT r.id FROM reservation r"
                + " JOIN shift_details s ON s.id = r.shift_id WHERE s.branch_office_id = :branchOfficeId)"
                + " ORDER BY v.date_of_creation DESC", Map.of("branchOfficeId", branchOfficeId));
    }

    @Override
    public boolean existsByReservationId(Long reservationId) {
        return exists("SELECT 1 FROM review WHERE reservation_id = :reservationId", Map.of("reservationId", reservationId));
    }
}
