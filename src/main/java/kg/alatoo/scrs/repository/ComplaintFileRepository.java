package kg.alatoo.scrs.repository;

import kg.alatoo.scrs.entity.ComplaintFile;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ComplaintFileRepository extends JpaRepository<ComplaintFile, Long> {

    List<ComplaintFile> findByComplaintIdOrderByUploadedAt(Long complaintId);
}
