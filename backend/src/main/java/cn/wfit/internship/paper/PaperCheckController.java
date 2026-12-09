package cn.wfit.internship.paper;

import cn.wfit.internship.auth.CurrentUser;
import cn.wfit.internship.common.api.ApiResponse;
import cn.wfit.internship.common.api.PageResponse;
import cn.wfit.internship.material.dto.AuditQueueResponse;
import cn.wfit.internship.material.dto.SubmissionResponse;
import cn.wfit.internship.paper.dto.ArchiveResponse;
import cn.wfit.internship.paper.dto.ArchiveZipRequest;
import cn.wfit.internship.paper.dto.PaperCheckRequest;
import jakarta.validation.Valid;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;

@RestController
@RequestMapping("/api/v1")
public class PaperCheckController {

    private final PaperCheckService paperCheckService;

    public PaperCheckController(PaperCheckService paperCheckService) {
        this.paperCheckService = paperCheckService;
    }

    @GetMapping("/paper-checks")
    @PreAuthorize("hasAnyAuthority('material:college-audit', 'batch:manage')")
    public ApiResponse<PageResponse<AuditQueueResponse>> listPending(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int pageSize,
            @AuthenticationPrincipal CurrentUser currentUser
    ) {
        return ApiResponse.success(paperCheckService.listPending(page, pageSize, currentUser));
    }

    @PostMapping("/paper-checks/{submissionId}/check")
    @PreAuthorize("hasAnyAuthority('material:college-audit', 'batch:manage')")
    public ApiResponse<SubmissionResponse> check(
            @PathVariable Long submissionId,
            @Valid @RequestBody PaperCheckRequest request,
            @AuthenticationPrincipal CurrentUser currentUser
    ) {
        return ApiResponse.success(paperCheckService.check(submissionId, request, currentUser));
    }

    @GetMapping("/archive")
    @PreAuthorize("hasAnyAuthority('material:college-audit', 'batch:manage')")
    public ApiResponse<PageResponse<ArchiveResponse>> listArchived(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int pageSize,
            @RequestParam(required = false) Long batchId,
            @AuthenticationPrincipal CurrentUser currentUser
    ) {
        return ApiResponse.success(paperCheckService.listArchived(page, pageSize, batchId, currentUser));
    }

    @PostMapping("/archive/zip")
    @PreAuthorize("hasAnyAuthority('material:college-audit', 'batch:manage')")
    public ResponseEntity<InputStreamResource> downloadZip(
            @Valid @RequestBody ArchiveZipRequest request,
            @AuthenticationPrincipal CurrentUser currentUser
    ) throws Exception {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        paperCheckService.writeZip(request, output, currentUser);
        byte[] bytes = output.toByteArray();
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"wfit-archive-" + System.currentTimeMillis() + ".zip\"")
                .contentType(MediaType.parseMediaType("application/zip"))
                .contentLength(bytes.length)
                .body(new InputStreamResource(new java.io.ByteArrayInputStream(bytes)));
    }
}