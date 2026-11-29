package kg.alatoo.scrs.controller;

import io.swagger.v3.oas.annotations.tags.Tag;
import kg.alatoo.scrs.dto.ComplaintDtos.FileResponse;
import kg.alatoo.scrs.entity.User;
import kg.alatoo.scrs.service.FileStorageService;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;
import java.util.List;

@Tag(name = "Attachments")
@RestController
@RequestMapping("/api/complaints/{complaintId}/files")
@RequiredArgsConstructor
public class FileController {

    private final FileStorageService fileService;

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public FileResponse upload(@PathVariable Long complaintId, @RequestParam("file") MultipartFile file,
                               @AuthenticationPrincipal User user) {
        return fileService.upload(complaintId, file, user);
    }

    @GetMapping
    public List<FileResponse> list(@PathVariable Long complaintId, @AuthenticationPrincipal User user) {
        return fileService.list(complaintId, user);
    }

    @GetMapping("/{fileId}")
    public ResponseEntity<Resource> download(@PathVariable Long complaintId, @PathVariable Long fileId,
                                             @AuthenticationPrincipal User user) {
        var d = fileService.download(complaintId, fileId, user);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(d.contentType()))
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(d.name(), StandardCharsets.UTF_8).build().toString())
                .header("X-Content-Type-Options", "nosniff")
                .body(d.resource());
    }

    @DeleteMapping("/{fileId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long complaintId, @PathVariable Long fileId, @AuthenticationPrincipal User user) {
        fileService.delete(complaintId, fileId, user);
    }
}
