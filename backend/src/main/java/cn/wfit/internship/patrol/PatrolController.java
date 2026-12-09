package cn.wfit.internship.patrol;

import cn.wfit.internship.auth.CurrentUser;
import cn.wfit.internship.common.api.ApiResponse;
import cn.wfit.internship.common.api.PageResponse;
import cn.wfit.internship.patrol.dto.PatrolRequest;
import cn.wfit.internship.patrol.dto.PatrolResponse;
import jakarta.validation.Valid;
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
@RequestMapping("/api/v1/patrols")
public class PatrolController {

    private final PatrolService patrolService;

    public PatrolController(PatrolService patrolService) {
        this.patrolService = patrolService;
    }

    @GetMapping
    public ApiResponse<PageResponse<PatrolResponse>> list(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int pageSize,
            @AuthenticationPrincipal CurrentUser currentUser
    ) {
        return ApiResponse.success(patrolService.list(page, pageSize, currentUser));
    }

    @GetMapping("/{id}")
    public ApiResponse<PatrolResponse> get(
            @PathVariable Long id,
            @AuthenticationPrincipal CurrentUser currentUser
    ) {
        return ApiResponse.success(patrolService.find(id, currentUser));
    }

    @PostMapping
    @PreAuthorize("hasAuthority('material:audit')")
    public ApiResponse<PatrolResponse> create(
            @Valid @RequestBody PatrolRequest request,
            @AuthenticationPrincipal CurrentUser currentUser
    ) {
        return ApiResponse.success(patrolService.create(request, currentUser));
    }
}
