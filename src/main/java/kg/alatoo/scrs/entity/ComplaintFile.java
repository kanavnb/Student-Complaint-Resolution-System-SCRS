package kg.alatoo.scrs.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Getter
@NoArgsConstructor
@Entity
@Table(name = "complaint_files")
public class ComplaintFile {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Name the user uploaded, shown in the UI. */
    @Column(nullable = false)
    private String originalName;

    /** Random name on disk, so user input never becomes part of a path. */
    @Column(nullable = false, unique = true)
    private String storedName;

    @Column(nullable = false, length = 100)
    private String contentType;

    private long size;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "complaint_id", nullable = false)
    private Complaint complaint;

    @Column(nullable = false)
    private Instant uploadedAt = Instant.now();

    public ComplaintFile(String originalName, String storedName, String contentType, long size, Complaint complaint) {
        this.originalName = originalName;
        this.storedName = storedName;
        this.contentType = contentType;
        this.size = size;
        this.complaint = complaint;
    }
}
