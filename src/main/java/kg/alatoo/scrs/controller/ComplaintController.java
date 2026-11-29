package kg.alatoo.scrs.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import kg.alatoo.scrs.dto.ComplaintDtos.*;
import kg.alatoo.scrs.dto.PageResponse;
import kg.alatoo.scrs.entity.ComplaintStatus;
import kg.alatoo.scrs.entity.ComplaintType;
import kg.alatoo.scrs.entity.User;
import kg.alatoo.scrs.service.ComplaintService;
import kg.alatoo.scrs.service.VoteService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@Tag(name = "Complaints")
@RestController
@RequestMapping("/api/complaints")
@RequiredArgsConstructor
public class ComplaintController {

    private final ComplaintService complaintService;
    private final VoteService voteService;

    @Operation(summary = "Submit a complaint (students)")
    @PostMapping
    @PreAuthorize("hasRole('STUDENT')")
    @ResponseStatus(HttpStatus.CREATED)
    public ComplaintDetails create(@Valid @RequestBody CreateComplaintRequest request,
                                   @AuthenticationPrincipal User user) {
        return complaintService.create(request, user);
    }

    @Operation(summary = "List complaints: own for students, all for staff (filterable)")
    @GetMapping
    public PageResponse<ComplaintSummary> list(@RequestParam(required = false) ComplaintStatus status,
                                               @RequestParam(required = false) ComplaintType type,
                                               @RequestParam(defaultValue = "false") boolean assignedToMe,
                                               @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC)
                                               Pageable pageable,
                                               @AuthenticationPrincipal User user) {
        return complaintService.list(user, status, type, assignedToMe, pageable);
    }

    @Operation(summary = "Resolved complaints from all students, anonymized, open for rating")
    @GetMapping("/public")
    public PageResponse<ComplaintSummary> listPublic(@RequestParam(required = false) ComplaintType type,
                                                     @PageableDefault(size = 20, sort = "resolvedAt", direction = Sort.Direction.DESC)
                                                     Pageable pageable) {
        return complaintService.listPublic(type, pageable);
    }

    @Operation(summary = "Complaint counts by status (staff)")
    @GetMapping("/stats")
    @PreAuthorize("hasAnyRole('STAFF','ADMIN')")
    public Map<ComplaintStatus, Long> stats() {
        return complaintService.statsByStatus();
    }

    @GetMapping("/{id}")
    public ComplaintDetails get(@PathVariable Long id, @AuthenticationPrincipal User user) {
        return complaintService.get(id, user);
    }

    @Operation(summary = "Edit a complaint while it is still NEW (author)")
    @PutMapping("/{id}")
    public ComplaintDetails update(@PathVariable Long id, @Valid @RequestBody CreateComplaintRequest request,
                                   @AuthenticationPrincipal User user) {
        return complaintService.update(id, request, user);
    }

    @Operation(summary = "Delete: author while NEW, or admin")
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id, @AuthenticationPrincipal User user) {
        complaintService.delete(id, user);
    }

    // ---- workflow ----

    @Operation(summary = "Assign to a staff member (staff): NEW -> ASSIGNED, or reassign")
    @PostMapping("/{id}/assign")
    public ComplaintDetails assign(@PathVariable Long id, @Valid @RequestBody AssignRequest request,
                                   @AuthenticationPrincipal User user) {
        return complaintService.assign(id, request.staffId(), user);
    }

    @Operation(summary = "Start work (assignee): ASSIGNED -> IN_PROGRESS")
    @PostMapping("/{id}/start")
    public ComplaintDetails start(@PathVariable Long id, @AuthenticationPrincipal User user) {
        return complaintService.startWork(id, user);
    }

    @Operation(summary = "Announce resolution (assignee): IN_PROGRESS -> RESOLUTION_ANNOUNCED")
    @PostMapping("/{id}/resolve")
    public ComplaintDetails resolve(@PathVariable Long id, @Valid @RequestBody ResolutionRequest request,
                                    @AuthenticationPrincipal User user) {
        return complaintService.announceResolution(id, request.resolution(), user);
    }

    @Operation(summary = "Accept or reject the resolution (author)")
    @PostMapping("/{id}/confirm")
    public ComplaintDetails confirm(@PathVariable Long id, @Valid @RequestBody ConfirmRequest request,
                                    @AuthenticationPrincipal User user) {
        return complaintService.confirm(id, request, user);
    }

    @Operation(summary = "Close (staff)")
    @PostMapping("/{id}/close")
    public ComplaintDetails close(@PathVariable Long id, @RequestBody(required = false) Map<String, String> body,
                                  @AuthenticationPrincipal User user) {
        return complaintService.close(id, body == null ? null : body.get("comment"), user);
    }

    // ---- ratings ----

    @Operation(summary = "Rate a resolution 1-5 (students, once; re-voting updates)")
    @PutMapping("/{id}/vote")
    public VoteStats vote(@PathVariable Long id, @Valid @RequestBody VoteRequest request,
                          @AuthenticationPrincipal User user) {
        return voteService.vote(id, request.rating(), user);
    }

    @DeleteMapping("/{id}/vote")
    public VoteStats removeVote(@PathVariable Long id, @AuthenticationPrincipal User user) {
        return voteService.removeVote(id, user);
    }

    @GetMapping("/{id}/votes")
    public VoteStats votes(@PathVariable Long id, @AuthenticationPrincipal User user) {
        return voteService.stats(id, user);
    }
}
