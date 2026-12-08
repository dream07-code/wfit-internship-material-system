package cn.wfit.internship.file;

import cn.wfit.internship.auth.CurrentUser;
import cn.wfit.internship.common.api.ApiResponse;
import cn.wfit.internship.file.dto.UploadedFileResponse;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;

@RestController
public class FileController {

    private final FileService fileService;

    public FileController(FileService fileService) {
        this.fileService = fileService;
    }

    @PostMapping("/api/v1/files")
    public ApiResponse<UploadedFileResponse> upload(
            @RequestParam("file") MultipartFile file,
            @AuthenticationPrincipal CurrentUser currentUser,
            @RequestParam(required = false) String batchCode,
            @RequestParam(required = false) String deptCode,
            @RequestParam(required = false) String majorCode,
            @RequestParam(required = false) String studentNo,
            @RequestParam(required = false) String materialCode
    ) {
        return ApiResponse.success(fileService.upload(
                file, currentUser, batchCode, deptCode, majorCode, studentNo, materialCode));
    }

    @GetMapping("/api/v1/files/{id}/download")
    public ResponseEntity<InputStreamResource> download(
            @PathVariable Long id,
            @AuthenticationPrincipal CurrentUser currentUser
    ) {
        FileService.DownloadedFile file = fileService.open(id, currentUser);
        ContentDisposition disposition = ContentDisposition.attachment()
                .filename(file.originalName(), StandardCharsets.UTF_8)
                .build();
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(file.mimeType()))
                .contentLength(file.size())
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .body(new InputStreamResource(file.stream()));
    }
}
