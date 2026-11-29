package kg.alatoo.scrs.service;

import kg.alatoo.scrs.dto.ComplaintDtos.FileResponse;
import kg.alatoo.scrs.entity.Complaint;
import kg.alatoo.scrs.entity.ComplaintFile;
import kg.alatoo.scrs.entity.ComplaintStatus;
import kg.alatoo.scrs.entity.User;
import kg.alatoo.scrs.entity.UserRole;
import kg.alatoo.scrs.exception.ApiException;
import kg.alatoo.scrs.repository.ComplaintFileRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.PathResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Attachments live on disk under random names; the database keeps the original name and owner. */
@Slf4j
@Service
@Transactional
public class FileStorageService {

    /** Allowed types, with the extension used on disk. */
    private static final Map<String, String> ALLOWED = Map.of(
            "image/jpeg", ".jpg",
            "image/png", ".png",
            "image/gif", ".gif",
            "application/pdf", ".pdf",
            "text/plain", ".txt",
            "application/msword", ".doc",
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document", ".docx");

    private static final int MAX_FILES_PER_COMPLAINT = 5;

    private final Path root;
    private final ComplaintService complaintService;
    private final ComplaintFileRepository fileRepository;

    public FileStorageService(@Value("${app.upload-dir}") String uploadDir,
                              ComplaintService complaintService,
                              ComplaintFileRepository fileRepository) {
        this.root = Path.of(uploadDir).toAbsolutePath().normalize();
        this.complaintService = complaintService;
        this.fileRepository = fileRepository;
        try {
            Files.createDirectories(root);
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot create upload directory " + root, e);
        }
    }

    public FileResponse upload(Long complaintId, MultipartFile file, User user) {
        Complaint c = complaintService.find(complaintId);
        if (!c.isOwnedBy(user) && !user.isStaffOrAdmin()) {
            throw ApiException.forbidden("You cannot attach files to this complaint");
        }
        if (c.getStatus() == ComplaintStatus.CLOSED) {
            throw ApiException.conflict("Closed complaints do not accept files");
        }
        if (file == null || file.isEmpty()) {
            throw ApiException.badRequest("Choose a file to upload");
        }
        String extension = ALLOWED.get(file.getContentType());
        if (extension == null) {
            throw ApiException.badRequest("Allowed files: JPG, PNG, GIF, PDF, TXT, DOC, DOCX");
        }
        if (fileRepository.findByComplaintIdOrderByUploadedAt(complaintId).size() >= MAX_FILES_PER_COMPLAINT) {
            throw ApiException.conflict("A complaint can have at most " + MAX_FILES_PER_COMPLAINT + " files");
        }

        String storedName = UUID.randomUUID() + extension;
        Path target = root.resolve(storedName);
        try (InputStream in = file.getInputStream()) {
            Files.copy(in, target);
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to store file", e);
        }
        deleteFromDiskOnRollback(target);

        String originalName = file.getOriginalFilename() == null ? storedName
                : Path.of(file.getOriginalFilename()).getFileName().toString();
        ComplaintFile saved = fileRepository.save(
                new ComplaintFile(originalName, storedName, file.getContentType(), file.getSize(), c));
        return FileResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public List<FileResponse> list(Long complaintId, User user) {
        Complaint c = complaintService.find(complaintId);
        requireParticipant(c, user);
        return fileRepository.findByComplaintIdOrderByUploadedAt(complaintId).stream().map(FileResponse::from).toList();
    }

    public record Download(Resource resource, String name, String contentType) {
    }

    @Transactional(readOnly = true)
    public Download download(Long complaintId, Long fileId, User user) {
        ComplaintFile f = findFile(complaintId, fileId);
        requireParticipant(f.getComplaint(), user);
        Path path = root.resolve(f.getStoredName());
        if (!Files.isReadable(path)) {
            throw ApiException.notFound("File", fileId);
        }
        return new Download(new PathResource(path), f.getOriginalName(), f.getContentType());
    }

    public void delete(Long complaintId, Long fileId, User user) {
        ComplaintFile f = findFile(complaintId, fileId);
        if (!f.getComplaint().isOwnedBy(user) && user.getRole() != UserRole.ADMIN) {
            throw ApiException.forbidden("Only the author or an admin can delete files");
        }
        fileRepository.delete(f);
        Path path = root.resolve(f.getStoredName());
        // remove from disk only once the database change is committed
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                try {
                    Files.deleteIfExists(path);
                } catch (IOException e) {
                    log.warn("Could not delete {}", path, e);
                }
            }
        });
    }

    /** Attachments may contain personal data, so only the author and staff can open them. */
    private static void requireParticipant(Complaint c, User user) {
        if (!c.isOwnedBy(user) && !user.isStaffOrAdmin()) {
            throw ApiException.forbidden("You cannot view files of this complaint");
        }
    }

    private ComplaintFile findFile(Long complaintId, Long fileId) {
        return fileRepository.findById(fileId)
                .filter(f -> f.getComplaint().getId().equals(complaintId))
                .orElseThrow(() -> ApiException.notFound("File", fileId));
    }

    private static void deleteFromDiskOnRollback(Path path) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status != STATUS_COMMITTED) {
                    try {
                        Files.deleteIfExists(path);
                    } catch (IOException ignored) {
                        // best effort
                    }
                }
            }
        });
    }
}
