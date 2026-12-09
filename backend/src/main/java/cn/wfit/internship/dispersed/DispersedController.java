package cn.wfit.internship.dispersed;

import cn.wfit.internship.auth.CurrentUser;
import cn.wfit.internship.common.api.ApiResponse;
import cn.wfit.internship.common.api.PageResponse;
import cn.wfit.internship.dispersed.dto.DispersedApplicationRequest;
import cn.wfit.internship.dispersed.dto.DispersedApplicationResponse;
import cn.wfit.internship.dispersed.dto.DispersedLetterRequest;
import cn.wfit.internship.dispersed.dto.DispersedLetterResponse;
import cn.wfit.internship.dispersed.dto.DispersedReviewRequest;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/dispersed-applications")
public class DispersedController {

    private final DispersedService dispersedService;

    public DispersedController(DispersedService dispersedService) {
        this.dispersedService = dispersedService;
    }

    @GetMapping
    public ApiResponse<PageResponse<DispersedApplicationResponse>> list(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int pageSize,
            @AuthenticationPrincipal CurrentUser currentUser
    ) {
        return ApiResponse.success(dispersedService.list(page, pageSize, currentUser));
    }

    @GetMapping("/{id}")
    public ApiResponse<DispersedApplicationResponse> get(
            @PathVariable Long id,
            @AuthenticationPrincipal CurrentUser currentUser
    ) {
        return ApiResponse.success(dispersedService.find(id, currentUser));
    }

    @PostMapping
    public ApiResponse<DispersedApplicationResponse> create(
            @Valid @RequestBody DispersedApplicationRequest request,
            @AuthenticationPrincipal CurrentUser currentUser
    ) {
        return ApiResponse.success(dispersedService.create(request, currentUser));
    }

    @PostMapping("/{id}/teacher-review")
    public ApiResponse<DispersedApplicationResponse> teacherReview(
            @PathVariable Long id,
            @Valid @RequestBody DispersedReviewRequest request,
            @AuthenticationPrincipal CurrentUser currentUser
    ) {
        return ApiResponse.success(dispersedService.review(id, request, currentUser, "teacher"));
    }

    @PostMapping("/{id}/college-review")
    public ApiResponse<DispersedApplicationResponse> collegeReview(
            @PathVariable Long id,
            @Valid @RequestBody DispersedReviewRequest request,
            @AuthenticationPrincipal CurrentUser currentUser
    ) {
        return ApiResponse.success(dispersedService.review(id, request, currentUser, "college"));
    }

    @PostMapping("/{id}/letter")
    public ApiResponse<DispersedLetterResponse> requestLetter(
            @PathVariable Long id,
            @Valid @RequestBody DispersedLetterRequest request,
            @AuthenticationPrincipal CurrentUser currentUser
    ) {
        return ApiResponse.success(dispersedService.requestLetter(id, request, currentUser));
    }

    @PostMapping("/letters/{letterId}/receive")
    public ApiResponse<DispersedLetterResponse> markReceived(
            @PathVariable Long letterId,
            @AuthenticationPrincipal CurrentUser currentUser
    ) {
        return ApiResponse.success(dispersedService.markReceived(letterId, currentUser));
    }
}
