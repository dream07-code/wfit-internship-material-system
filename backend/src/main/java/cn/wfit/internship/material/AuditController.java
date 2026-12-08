package cn.wfit.internship.material;

import cn.wfit.internship.auth.CurrentUser;
import cn.wfit.internship.common.api.ApiResponse;
import cn.wfit.internship.common.api.PageResponse;
import cn.wfit.internship.material.dto.AuditDecisionRequest;
import cn.wfit.internship.material.dto.AuditQueueResponse;
import cn.wfit.internship.material.dto.BatchAuditRequest;
import cn.wfit.internship.material.dto.BatchAuditResponse;
import cn.wfit.internship.material.dto.SubmissionResponse;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/audits")
public class AuditController {

    private final AuditService auditService;

    public AuditController(AuditService auditService) {
        this.auditService = auditService;
    }

    @GetMapping
    @PreAuthorize("hasAnyAuthority('material:audit', 'material:college-audit')")
    public ApiResponse<PageResponse<AuditQueueResponse>> list(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int pageSize,
            @AuthenticationPrincipal CurrentUser currentUser
    ) {
        return ApiResponse.success(auditService.listPending(page, pageSize, currentUser));
    }

    @PostMapping("/{submissionId}/approve")
    @PreAuthorize("hasAnyAuthority('material:audit', 'material:college-audit')")
    public ApiResponse<SubmissionResponse> approve(
            @PathVariable Long submissionId,
            @RequestBody AuditDecisionRequest request,
            @AuthenticationPrincipal CurrentUser currentUser
    ) {
        return ApiResponse.success(auditService.approve(submissionId, request, currentUser));
    }

    @PostMapping("/{submissionId}/return")
    @PreAuthorize("hasAnyAuthority('material:audit', 'material:college-audit')")
    public ApiResponse<SubmissionResponse> returnSubmission(
            @PathVariable Long submissionId,
            @RequestBody AuditDecisionRequest request,
            @AuthenticationPrincipal CurrentUser currentUser
    ) {
        return ApiResponse.success(auditService.returnSubmission(submissionId, request, currentUser));
    }

    @PostMapping("/batch-approve")
    @PreAuthorize("hasAnyAuthority('material:audit', 'material:college-audit')")
    public ApiResponse<BatchAuditResponse> batchApprove(
            @RequestBody BatchAuditRequest request,
            @AuthenticationPrincipal CurrentUser currentUser
    ) {
        return ApiResponse.success(auditService.batchApprove(request, currentUser));
    }
}
