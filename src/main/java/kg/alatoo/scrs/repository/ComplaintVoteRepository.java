package kg.alatoo.scrs.repository;

import kg.alatoo.scrs.entity.ComplaintVote;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface ComplaintVoteRepository extends JpaRepository<ComplaintVote, Long> {

    Optional<ComplaintVote> findByComplaintIdAndUserId(Long complaintId, Long userId);

    long countByComplaintId(Long complaintId);

    @Query("SELECT AVG(v.rating) FROM ComplaintVote v WHERE v.complaint.id = :complaintId")
    Double averageRating(@Param("complaintId") Long complaintId);
}
