package kg.alatoo.scrs.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import kg.alatoo.scrs.entity.*;

import java.time.Instant;
import java.util.List;

public final class ComplaintDtos {

    private ComplaintDtos() {
    }

    /** departmentId is optional: without it the complaint is routed by its type. */
    public record CreateComplaintRequest(
            @NotBlank @Size(max = 200) String title,
            @NotBlank @Size(max = 2000) String description,
            @NotNull ComplaintType type,
            Long departmentId) {
    }

    public record StatusChangeRequest(
            @NotNull ComplaintStatus status,
            @Size(max = 1000) String comment) {
    }

    public record AssignRequest(@NotNull Long staffId) {
    }

    public record ResolutionRequest(@NotBlank @Size(max = 2000) String resolution) {
    }

    /** The student accepts the resolution, or rejects it with a reason. */
    public record ConfirmRequest(boolean accepted, @Size(max = 1000) String comment) {
    }

    public record VoteRequest(@NotNull @Min(1) @Max(5) Integer rating) {
    }

    public record VoteStats(long voteCount, double averageRating, Integer myRating) {
    }

    public record HistoryEntry(ComplaintStatus from, ComplaintStatus to, UserSummary changedBy,
                               String comment, Instant changedAt) {

        static HistoryEntry from(ComplaintStatusHistory h) {
            return new HistoryEntry(h.getFromStatus(), h.getToStatus(), UserSummary.from(h.getChangedBy()),
                    h.getComment(), h.getChangedAt());
        }
    }

    public record FileResponse(Long id, String name, String contentType, long size, Instant uploadedAt) {

        public static FileResponse from(ComplaintFile f) {
            return new FileResponse(f.getId(), f.getOriginalName(), f.getContentType(), f.getSize(), f.getUploadedAt());
        }
    }

    /** Row in a list: no history or files, so list pages stay one query. */
    public record ComplaintSummary(Long id, String title, ComplaintType type, ComplaintStatus status,
                                   DepartmentDtos.DepartmentResponse department, UserSummary createdBy,
                                   UserSummary assignedTo, Instant createdAt, Instant updatedAt) {

        public static ComplaintSummary from(Complaint c) {
            return new ComplaintSummary(c.getId(), c.getTitle(), c.getType(), c.getStatus(),
                    DepartmentDtos.DepartmentResponse.from(c.getDepartment()), UserSummary.from(c.getCreatedBy()),
                    UserSummary.from(c.getAssignedTo()), c.getCreatedAt(), c.getUpdatedAt());
        }
    }

    public record ComplaintDetails(Long id, String title, String description, ComplaintType type,
                                   ComplaintStatus status, DepartmentDtos.DepartmentResponse department,
                                   UserSummary createdBy, UserSummary assignedTo, String resolution,
                                   Instant createdAt, Instant updatedAt, Instant resolvedAt,
                                   List<HistoryEntry> history, List<FileResponse> files, VoteStats votes) {

        public static ComplaintDetails from(Complaint c, VoteStats votes) {
            return new ComplaintDetails(c.getId(), c.getTitle(), c.getDescription(), c.getType(), c.getStatus(),
                    DepartmentDtos.DepartmentResponse.from(c.getDepartment()), UserSummary.from(c.getCreatedBy()),
                    UserSummary.from(c.getAssignedTo()), c.getResolution(), c.getCreatedAt(), c.getUpdatedAt(),
                    c.getResolvedAt(), c.getHistory().stream().map(HistoryEntry::from).toList(),
                    c.getFiles().stream().map(FileResponse::from).toList(), votes);
        }
    }
}
