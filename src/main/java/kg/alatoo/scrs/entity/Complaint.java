package kg.alatoo.scrs.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "complaints", indexes = {
        @Index(name = "idx_complaint_status", columnList = "status"),
        @Index(name = "idx_complaint_created_by", columnList = "created_by")
})
public class Complaint {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ComplaintType type;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private ComplaintStatus status = ComplaintStatus.NEW;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "created_by", nullable = false)
    private User createdBy;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "assigned_to")
    private User assignedTo;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "department_id")
    private Department department;

    @Column(columnDefinition = "TEXT")
    private String resolution;

    @OneToMany(mappedBy = "complaint", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("changedAt ASC")
    private List<ComplaintStatusHistory> history = new ArrayList<>();

    @OneToMany(mappedBy = "complaint", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<ComplaintFile> files = new ArrayList<>();

    @OneToMany(mappedBy = "complaint", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<ComplaintVote> votes = new ArrayList<>();

    @Column(nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    @Column(nullable = false)
    private Instant updatedAt = Instant.now();

    private Instant resolvedAt;

    public Complaint(String title, String description, ComplaintType type, User createdBy, Department department) {
        this.title = title;
        this.description = description;
        this.type = type;
        this.createdBy = createdBy;
        this.department = department;
    }

    public boolean isOwnedBy(User user) {
        return createdBy.getId().equals(user.getId());
    }

    /** Moves the complaint along the workflow and records who did it. */
    public void changeStatus(ComplaintStatus next, User by, String comment) {
        ComplaintStatus previous = this.status;
        this.status = next;
        this.updatedAt = Instant.now();
        if (next == ComplaintStatus.RESOLUTION_ANNOUNCED) {
            this.resolvedAt = updatedAt;
        }
        history.add(new ComplaintStatusHistory(this, previous, next, by, comment));
    }

    @PreUpdate
    void touch() {
        this.updatedAt = Instant.now();
    }
}
