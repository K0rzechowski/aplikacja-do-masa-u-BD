package emino.backend.store;

import java.util.List;
import java.util.Optional;

import emino.backend.models.Review;

public interface ReviewStore extends CrudStore<Review, Long> {

    Optional<Review> findByReservationId(Long reservationId);

    List<Review> findByReservationShiftBranchOfficeId(Long branchOfficeId);

    boolean existsByReservationId(Long reservationId);
}
