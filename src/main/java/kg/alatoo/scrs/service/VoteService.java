package kg.alatoo.scrs.service;

import kg.alatoo.scrs.dto.ComplaintDtos.VoteStats;
import kg.alatoo.scrs.entity.Complaint;
import kg.alatoo.scrs.entity.ComplaintVote;
import kg.alatoo.scrs.entity.User;
import kg.alatoo.scrs.entity.UserRole;
import kg.alatoo.scrs.exception.ApiException;
import kg.alatoo.scrs.repository.ComplaintVoteRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Students rate how well a complaint was resolved (1-5). One vote per student, re-voting updates it. */
@Service
@RequiredArgsConstructor
@Transactional
public class VoteService {

    private final ComplaintService complaintService;
    private final ComplaintVoteRepository voteRepository;

    public VoteStats vote(Long complaintId, int rating, User student) {
        if (student.getRole() != UserRole.STUDENT) {
            throw ApiException.forbidden("Only students can rate resolutions");
        }
        Complaint c = complaintService.find(complaintId);
        if (!c.getStatus().isResolved()) {
            throw ApiException.conflict("Only resolved complaints can be rated");
        }
        voteRepository.findByComplaintIdAndUserId(complaintId, student.getId())
                .ifPresentOrElse(v -> v.setRating(rating),
                        () -> voteRepository.save(new ComplaintVote(c, student, rating)));
        voteRepository.flush();
        return complaintService.voteStats(complaintId, student);
    }

    public VoteStats removeVote(Long complaintId, User student) {
        voteRepository.findByComplaintIdAndUserId(complaintId, student.getId()).ifPresent(voteRepository::delete);
        voteRepository.flush();
        return complaintService.voteStats(complaintId, student);
    }

    @Transactional(readOnly = true)
    public VoteStats stats(Long complaintId, User viewer) {
        Complaint c = complaintService.find(complaintId);
        if (!complaintService.canView(c, viewer)) {
            throw ApiException.forbidden("You cannot view this complaint");
        }
        return complaintService.voteStats(complaintId, viewer);
    }
}
