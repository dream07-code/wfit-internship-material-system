package cn.wfit.internship.material;

import cn.wfit.internship.auth.CurrentUser;
import cn.wfit.internship.common.api.ApiResponse;
import cn.wfit.internship.common.api.PageResponse;
import cn.wfit.internship.material.dto.SubmissionCreateRequest;
import cn.wfit.internship.material.dto.SubmissionResponse;
import cn.wfit.internship.material.dto.SubmissionUpdateRequest;
import cn.wfit.internship.material.dto.SubmissionVersionResponse;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/submissions")
public class SubmissionController {

    private final SubmissionService submissionService;

    public SubmissionController(SubmissionService submissionService) {
        this.submissionService = submissionService;
    }

    @GetMapping
    public ApiResponse<PageResponse<SubmissionResponse>> list(
            @org.springframework.web.bind.annotation.RequestParam(defaultValue = "1") int page,
            @org.springframework.web.bind.annotation.RequestParam(defaultValue = "20") int pageSize,
            @AuthenticationPrincipal CurrentUser currentUser
    ) {
        return ApiResponse.success(submissionService.list(page, pageSize, currentUser));
    }
    @PostMapping
    public ApiResponse<SubmissionResponse> create(
            @RequestBody SubmissionCreateRequest request,
            @AuthenticationPrincipal CurrentUser currentUser
    ) {
        return ApiResponse.success(submissionService.createDraft(request, currentUser));
    }

    @PutMapping("/{id}/draft")
    public ApiResponse<SubmissionResponse> updateDraft(
            @PathVariable Long id,
            @RequestBody SubmissionUpdateRequest request,
            @AuthenticationPrincipal CurrentUser currentUser
    ) {
        return ApiResponse.success(submissionService.updateDraft(id, request, currentUser));
    }

    @PostMapping("/{id}/submit")
    public ApiResponse<SubmissionResponse> submit(
            @PathVariable Long id,
            @RequestBody SubmissionUpdateRequest request,
            @AuthenticationPrincipal CurrentUser currentUser
    ) {
        return ApiResponse.success(submissionService.submit(id, request, currentUser));
    }

    @GetMapping("/{id}/versions")
    public ApiResponse<List<SubmissionVersionResponse>> versions(
            @PathVariable Long id,
            @AuthenticationPrincipal CurrentUser currentUser
    ) {
        return ApiResponse.success(submissionService.versions(id, currentUser));
    }
}
