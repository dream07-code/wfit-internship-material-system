package cn.wfit.internship.score;

import cn.wfit.internship.auth.CurrentUser;
import cn.wfit.internship.common.api.ApiResponse;
import cn.wfit.internship.common.api.PageResponse;
import cn.wfit.internship.score.dto.ScoreInputRequest;
import cn.wfit.internship.score.dto.ScoreResponse;
import cn.wfit.internship.score.dto.ScoreReviewRequest;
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
@RequestMapping("/api/v1/scores")
public class ScoreController {

    private final ScoreService scoreService;

    public ScoreController(ScoreService scoreService) {
        this.scoreService = scoreService;
    }

    @GetMapping
    public ApiResponse<PageResponse<ScoreResponse>> list(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int pageSize,
            @RequestParam(required = false) Long batchId,
            @AuthenticationPrincipal CurrentUser currentUser
    ) {
        return ApiResponse.success(scoreService.list(page, pageSize, batchId, currentUser));
    }

    @PostMapping
    public ApiResponse<ScoreResponse> input(
            @Valid @RequestBody ScoreInputRequest request,
            @AuthenticationPrincipal CurrentUser currentUser
    ) {
        return ApiResponse.success(scoreService.input(request, currentUser));
    }

    @PostMapping("/{id}/college-review")
    public ApiResponse<ScoreResponse> collegeReview(
            @PathVariable Long id,
            @Valid @RequestBody ScoreReviewRequest request,
            @AuthenticationPrincipal CurrentUser currentUser
    ) {
        return ApiResponse.success(scoreService.review(id, request, currentUser, "college"));
    }

    @PostMapping("/{id}/school-review")
    public ApiResponse<ScoreResponse> schoolReview(
            @PathVariable Long id,
            @Valid @RequestBody ScoreReviewRequest request,
            @AuthenticationPrincipal CurrentUser currentUser
    ) {
        return ApiResponse.success(scoreService.review(id, request, currentUser, "school"));
    }

    @PostMapping("/{id}/publish")
    public ApiResponse<ScoreResponse> publish(
            @PathVariable Long id,
            @AuthenticationPrincipal CurrentUser currentUser
    ) {
        return ApiResponse.success(scoreService.publish(id, currentUser));
    }
}