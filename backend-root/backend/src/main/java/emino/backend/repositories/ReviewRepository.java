package emino.backend.repositories;

import emino.backend.store.ReviewStore;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import emino.backend.models.Review;

public interface ReviewRepository extends JpaRepository<Review, Long>, ReviewStore {
    Optional<Review> findByReservationId(Long reservationId);

    List<Review> findByReservationShiftBranchOfficeId(Long branchOfficeId);

    boolean existsByReservationId(Long reservationId);
}
