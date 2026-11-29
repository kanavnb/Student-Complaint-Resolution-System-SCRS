package kg.alatoo.scrs.repository;

import kg.alatoo.scrs.entity.Complaint;
import kg.alatoo.scrs.entity.ComplaintStatus;
import kg.alatoo.scrs.entity.ComplaintType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface ComplaintRepository extends JpaRepository<Complaint, Long> {

    /**
     * One query for every list screen. Null filters are ignored, so the same method serves
     * "my complaints", "assigned to me" and the staff view with status/type filters.
     */
    @EntityGraph(attributePaths = {"createdBy", "assignedTo", "department"})
    @Query("""
            SELECT c FROM Complaint c
            WHERE (:createdById IS NULL OR c.createdBy.id = :createdById)
              AND (:assignedToId IS NULL OR c.assignedTo.id = :assignedToId)
              AND (:status IS NULL OR c.status = :status)
              AND (:type IS NULL OR c.type = :type)
            """)
    Page<Complaint> search(@Param("createdById") Long createdById,
                           @Param("assignedToId") Long assignedToId,
                           @Param("status") ComplaintStatus status,
                           @Param("type") ComplaintType type,
                           Pageable pageable);

    @EntityGraph(attributePaths = {"assignedTo", "department"})
    @Query("SELECT c FROM Complaint c WHERE c.status IN :statuses AND (:type IS NULL OR c.type = :type)")
    Page<Complaint> findByStatusIn(@Param("statuses") Collection<ComplaintStatus> statuses,
                                   @Param("type") ComplaintType type,
                                   Pageable pageable);

    @Query("SELECT c.status, COUNT(c) FROM Complaint c GROUP BY c.status")
    List<Object[]> countByStatus();
}
