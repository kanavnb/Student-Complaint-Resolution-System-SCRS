package kg.alatoo.scrs.service;

import kg.alatoo.scrs.dto.ComplaintDtos.*;
import kg.alatoo.scrs.dto.PageResponse;
import kg.alatoo.scrs.entity.*;
import kg.alatoo.scrs.exception.ApiException;
import kg.alatoo.scrs.repository.ComplaintRepository;
import kg.alatoo.scrs.repository.ComplaintVoteRepository;
import kg.alatoo.scrs.repository.DepartmentRepository;
import kg.alatoo.scrs.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.EnumMap;
import java.util.Map;

/**
 * Complaint workflow. Each action checks who may perform it and whether the current
 * status allows it (see {@link ComplaintStatus#canTransitionTo}).
 */
@Service
@RequiredArgsConstructor
@Transactional
public class ComplaintService {

    private final ComplaintRepository complaintRepository;
    private final DepartmentRepository departmentRepository;
    private final UserRepository userRepository;
    private final ComplaintVoteRepository voteRepository;

    public ComplaintDetails create(CreateComplaintRequest request, User student) {
        Department department = request.departmentId() != null
                ? departmentRepository.findById(request.departmentId())
                    .filter(Department::isActive)
                    .orElseThrow(() -> ApiException.badRequest("Department " + request.departmentId() + " is not available"))
                : departmentRepository.findFirstByTypeAndActiveTrueOrderById(request.type().defaultDepartmentType())
                    .orElse(null);

        Complaint complaint = new Complaint(request.title().trim(), request.description().trim(),
                request.type(), student, department);
        complaint.getHistory().add(new ComplaintStatusHistory(complaint, null, ComplaintStatus.NEW, student,
                department != null ? "Routed to " + department.getName() : "Submitted"));
        return toDetails(complaintRepository.save(complaint), student);
    }

    /**
     * Students see their own complaints; staff and admins see all and may filter.
     * {@code assignedToMe} narrows the staff view to their queue.
     */
    @Transactional(readOnly = true)
    public PageResponse<ComplaintSummary> list(User viewer, ComplaintStatus status, ComplaintType type,
                                               boolean assignedToMe, Pageable pageable) {
        Long createdBy = viewer.isStaffOrAdmin() ? null : viewer.getId();
        Long assignedTo = viewer.isStaffOrAdmin() && assignedToMe ? viewer.getId() : null;
        return PageResponse.of(complaintRepository.search(createdBy, assignedTo, status, type, pageable),
                ComplaintSummary::from);
    }

    /** Resolved complaints from everyone, without author names, for rating the university's responses. */
    @Transactional(readOnly = true)
    public PageResponse<ComplaintSummary> listPublic(ComplaintType type, Pageable pageable) {
        return PageResponse.of(
                complaintRepository.findByStatusIn(java.util.EnumSet.of(ComplaintStatus.RESOLUTION_ANNOUNCED,
                        ComplaintStatus.CONFIRMED_BY_STUDENT, ComplaintStatus.CLOSED), type, pageable),
                c -> anonymize(ComplaintSummary.from(c)));
    }

    @Transactional(readOnly = true)
    public ComplaintDetails get(Long id, User viewer) {
        Complaint c = find(id);
        if (!canView(c, viewer)) {
            throw ApiException.forbidden("You cannot view this complaint");
        }
        return toDetails(c, viewer);
    }

    public ComplaintDetails update(Long id, CreateComplaintRequest request, User student) {
        Complaint c = find(id);
        requireOwner(c, student);
        if (c.getStatus() != ComplaintStatus.NEW) {
            throw ApiException.conflict("Only NEW complaints can be edited");
        }
        c.setTitle(request.title().trim());
        c.setDescription(request.description().trim());
        c.setType(request.type());
        if (request.departmentId() != null) {
            c.setDepartment(departmentRepository.findById(request.departmentId())
                    .filter(Department::isActive)
                    .orElseThrow(() -> ApiException.badRequest("Department " + request.departmentId() + " is not available")));
        }
        return toDetails(c, student);
    }

    public ComplaintDetails assign(Long id, Long staffId, User actor) {
        requireStaff(actor);
        Complaint c = find(id);
        User staff = userRepository.findById(staffId)
                .filter(User::isStaffOrAdmin)
                .orElseThrow(() -> ApiException.badRequest("User " + staffId + " is not a staff member"));
        c.setAssignedTo(staff);
        if (c.getStatus() == ComplaintStatus.NEW) {
            transition(c, ComplaintStatus.ASSIGNED, actor, "Assigned to " + staff.getFullName());
        } else if (c.getStatus() == ComplaintStatus.ASSIGNED || c.getStatus() == ComplaintStatus.IN_PROGRESS) {
            c.getHistory().add(new ComplaintStatusHistory(c, c.getStatus(), c.getStatus(), actor,
                    "Reassigned to " + staff.getFullName()));
        } else {
            throw ApiException.conflict("A " + c.getStatus() + " complaint cannot be reassigned");
        }
        return toDetails(c, actor);
    }

    public ComplaintDetails startWork(Long id, User actor) {
        Complaint c = find(id);
        requireAssigneeOrAdmin(c, actor);
        transition(c, ComplaintStatus.IN_PROGRESS, actor, "Work started");
        return toDetails(c, actor);
    }

    public ComplaintDetails announceResolution(Long id, String resolution, User actor) {
        Complaint c = find(id);
        requireAssigneeOrAdmin(c, actor);
        c.setResolution(resolution.trim());
        transition(c, ComplaintStatus.RESOLUTION_ANNOUNCED, actor, "Resolution announced");
        return toDetails(c, actor);
    }

    public ComplaintDetails confirm(Long id, ConfirmRequest request, User student) {
        Complaint c = find(id);
        requireOwner(c, student);
        if (request.accepted()) {
            transition(c, ComplaintStatus.CONFIRMED_BY_STUDENT, student, request.comment());
        } else {
            transition(c, ComplaintStatus.IN_PROGRESS, student,
                    "Resolution rejected" + (request.comment() != null ? ": " + request.comment() : ""));
        }
        return toDetails(c, student);
    }

    public ComplaintDetails close(Long id, String comment, User actor) {
        requireStaff(actor);
        Complaint c = find(id);
        transition(c, ComplaintStatus.CLOSED, actor, comment);
        return toDetails(c, actor);
    }

    public void delete(Long id, User actor) {
        Complaint c = find(id);
        boolean ownerOfNew = c.isOwnedBy(actor) && c.getStatus() == ComplaintStatus.NEW;
        if (!ownerOfNew && actor.getRole() != UserRole.ADMIN) {
            throw ApiException.forbidden("Only the author of a NEW complaint or an admin can delete it");
        }
        complaintRepository.delete(c);
    }

    @Transactional(readOnly = true)
    public Map<ComplaintStatus, Long> statsByStatus() {
        Map<ComplaintStatus, Long> stats = new EnumMap<>(ComplaintStatus.class);
        for (ComplaintStatus s : ComplaintStatus.values()) {
            stats.put(s, 0L);
        }
        for (Object[] row : complaintRepository.countByStatus()) {
            stats.put((ComplaintStatus) row[0], (Long) row[1]);
        }
        return stats;
    }

    // ---- shared helpers, also used by votes and files ----

    Complaint find(Long id) {
        return complaintRepository.findById(id).orElseThrow(() -> ApiException.notFound("Complaint", id));
    }

    boolean canView(Complaint c, User viewer) {
        return viewer.isStaffOrAdmin() || c.isOwnedBy(viewer) || c.getStatus().isResolved();
    }

    VoteStats voteStats(Long complaintId, User viewer) {
        Double avg = voteRepository.averageRating(complaintId);
        Integer mine = voteRepository.findByComplaintIdAndUserId(complaintId, viewer.getId())
                .map(ComplaintVote::getRating).orElse(null);
        return new VoteStats(voteRepository.countByComplaintId(complaintId),
                avg == null ? 0.0 : Math.round(avg * 100.0) / 100.0, mine);
    }

    private ComplaintDetails toDetails(Complaint c, User viewer) {
        ComplaintDetails d = ComplaintDetails.from(c, voteStats(c.getId(), viewer));
        // other students may read resolved complaints, but not who wrote them
        if (!viewer.isStaffOrAdmin() && !c.isOwnedBy(viewer)) {
            return new ComplaintDetails(d.id(), d.title(), d.description(), d.type(), d.status(), d.department(),
                    null, d.assignedTo(), d.resolution(), d.createdAt(), d.updatedAt(), d.resolvedAt(),
                    d.history().stream().map(h -> new HistoryEntry(h.from(), h.to(), null, null, h.changedAt())).toList(),
                    java.util.List.of(), d.votes());
        }
        return d;
    }

    private static ComplaintSummary anonymize(ComplaintSummary s) {
        return new ComplaintSummary(s.id(), s.title(), s.type(), s.status(), s.department(), null,
                s.assignedTo(), s.createdAt(), s.updatedAt());
    }

    private static void transition(Complaint c, ComplaintStatus next, User actor, String comment) {
        if (!c.getStatus().canTransitionTo(next)) {
            throw ApiException.conflict("Cannot move complaint from " + c.getStatus() + " to " + next);
        }
        c.changeStatus(next, actor, comment);
    }

    private static void requireOwner(Complaint c, User user) {
        if (!c.isOwnedBy(user)) {
            throw ApiException.forbidden("Only the author of the complaint can do this");
        }
    }

    private static void requireStaff(User user) {
        if (!user.isStaffOrAdmin()) {
            throw ApiException.forbidden("Staff only");
        }
    }

    private static void requireAssigneeOrAdmin(Complaint c, User user) {
        boolean assignee = c.getAssignedTo() != null && c.getAssignedTo().getId().equals(user.getId());
        if (!assignee && user.getRole() != UserRole.ADMIN) {
            throw ApiException.forbidden("Only the assigned staff member or an admin can do this");
        }
    }
}
