package cn.wfit.internship.award;

import cn.wfit.internship.auth.CurrentUser;
import cn.wfit.internship.common.api.ApiResponse;
import cn.wfit.internship.common.api.PageResponse;
import cn.wfit.internship.award.dto.AwardApplicationRequest;
import cn.wfit.internship.award.dto.AwardApplicationResponse;
import cn.wfit.internship.award.dto.AwardObjectionRequest;
import cn.wfit.internship.award.dto.AwardPublicityRequest;
import cn.wfit.internship.award.dto.AwardPublicityResponse;
import cn.wfit.internship.award.dto.AwardReviewRequest;
import cn.wfit.internship.award.dto.AwardRuleRequest;
import cn.wfit.internship.award.dto.AwardRuleResponse;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/awards")
public class AwardController {

    private final AwardService awardService;

    public AwardController(AwardService awardService) {
        this.awardService = awardService;
    }

    @GetMapping("/rules")
    public ApiResponse<List<AwardRuleResponse>> listRules() {
        return ApiResponse.success(awardService.listRules());
    }

    @PostMapping("/rules")
    public ApiResponse<AwardRuleResponse> createRule(
            @Valid @RequestBody AwardRuleRequest request,
            @AuthenticationPrincipal CurrentUser currentUser
    ) {
        return ApiResponse.success(awardService.createRule(request, currentUser));
    }

    @PutMapping("/rules/{id}")
    public ApiResponse<AwardRuleResponse> updateRule(
            @PathVariable Long id,
            @Valid @RequestBody AwardRuleRequest request,
            @AuthenticationPrincipal CurrentUser currentUser
    ) {
        return ApiResponse.success(awardService.updateRule(id, request, currentUser));
    }

    @GetMapping("/applications")
    public ApiResponse<PageResponse<AwardApplicationResponse>> listApplications(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int pageSize,
            @RequestParam(required = false) String awardType,
            @AuthenticationPrincipal CurrentUser currentUser
    ) {
        return ApiResponse.success(awardService.listApplications(page, pageSize, awardType, currentUser));
    }

    @PostMapping("/applications")
    public ApiResponse<AwardApplicationResponse> createApplication(
            @Valid @RequestBody AwardApplicationRequest request,
            @AuthenticationPrincipal CurrentUser currentUser
    ) {
        return ApiResponse.success(awardService.createApplication(request, currentUser));
    }

    @PostMapping("/applications/{id}/college-review")
    public ApiResponse<AwardApplicationResponse> collegeReview(
            @PathVariable Long id,
            @Valid @RequestBody AwardReviewRequest request,
            @AuthenticationPrincipal CurrentUser currentUser
    ) {
        return ApiResponse.success(awardService.review(id, request, currentUser, "college"));
    }

    @PostMapping("/applications/{id}/school-review")
    public ApiResponse<AwardApplicationResponse> schoolReview(
            @PathVariable Long id,
            @Valid @RequestBody AwardReviewRequest request,
            @AuthenticationPrincipal CurrentUser currentUser
    ) {
        return ApiResponse.success(awardService.review(id, request, currentUser, "school"));
    }

    @PostMapping("/applications/{id}/objection")
    public ApiResponse<AwardApplicationResponse> addObjection(
            @PathVariable Long id,
            @Valid @RequestBody AwardObjectionRequest request,
            @AuthenticationPrincipal CurrentUser currentUser
    ) {
        return ApiResponse.success(awardService.addObjection(id, request, currentUser));
    }

    @GetMapping("/publicity")
    public ApiResponse<List<AwardPublicityResponse>> listPublicity() {
        return ApiResponse.success(awardService.listPublicity());
    }

    @PostMapping("/publicity")
    public ApiResponse<AwardPublicityResponse> createPublicity(
            @Valid @RequestBody AwardPublicityRequest request,
            @AuthenticationPrincipal CurrentUser currentUser
    ) {
        return ApiResponse.success(awardService.createPublicity(request, currentUser));
    }

    @PostMapping("/publicity/{id}/publish")
    public ApiResponse<AwardPublicityResponse> publishPublicity(
            @PathVariable Long id,
            @AuthenticationPrincipal CurrentUser currentUser
    ) {
        return ApiResponse.success(awardService.publishPublicity(id, currentUser));
    }
}