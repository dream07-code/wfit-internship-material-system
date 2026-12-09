package cn.wfit.internship.internship;

import cn.wfit.internship.auth.CurrentUser;
import cn.wfit.internship.common.api.ApiResponse;
import cn.wfit.internship.common.api.PageResponse;
import cn.wfit.internship.internship.dto.InternshipCreateRequest;
import cn.wfit.internship.internship.dto.InternshipResponse;
import cn.wfit.internship.internship.dto.InternshipUpdateRequest;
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

@RestController
@RequestMapping("/api/v1/internships")
public class StudentInternshipController {

    private final InternshipService internshipService;

    public StudentInternshipController(InternshipService internshipService) {
        this.internshipService = internshipService;
    }

    @GetMapping
    public ApiResponse<PageResponse<InternshipResponse>> list(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int pageSize,
            @AuthenticationPrincipal CurrentUser currentUser
    ) {
        return ApiResponse.success(internshipService.list(page, pageSize, currentUser));
    }

    @PostMapping
    public ApiResponse<InternshipResponse> create(
            @Valid @RequestBody InternshipCreateRequest request,
            @AuthenticationPrincipal CurrentUser currentUser
    ) {
        return ApiResponse.success(internshipService.create(request, currentUser));
    }

    @GetMapping("/{id}")
    public ApiResponse<InternshipResponse> get(
            @PathVariable Long id,
            @AuthenticationPrincipal CurrentUser currentUser
    ) {
        return ApiResponse.success(internshipService.find(id, currentUser));
    }

    @PutMapping("/{id}")
    public ApiResponse<InternshipResponse> update(
            @PathVariable Long id,
            @Valid @RequestBody InternshipUpdateRequest request,
            @AuthenticationPrincipal CurrentUser currentUser
    ) {
        return ApiResponse.success(internshipService.update(id, request, currentUser));
    }
}
