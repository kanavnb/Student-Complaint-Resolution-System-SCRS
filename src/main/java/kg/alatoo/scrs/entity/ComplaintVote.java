package kg.alatoo.scrs.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "complaint_votes",
        uniqueConstraints = @UniqueConstraint(name = "uk_vote_complaint_user", columnNames = {"complaint_id", "user_id"}))
public class ComplaintVote {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "complaint_id", nullable = false)
    private Complaint complaint;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(nullable = false)
    private int rating;

    @Column(nullable = false)
    private Instant votedAt = Instant.now();

    public ComplaintVote(Complaint complaint, User user, int rating) {
        this.complaint = complaint;
        this.user = user;
        this.rating = rating;
    }
}
