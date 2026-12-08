package cn.wfit.internship.system;

import cn.wfit.internship.auth.CurrentUser;
import cn.wfit.internship.common.api.ApiResponse;
import cn.wfit.internship.system.dto.DeptCreateRequest;
import cn.wfit.internship.system.dto.DeptResponse;
import cn.wfit.internship.system.dto.DeptUpdateRequest;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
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
@RequestMapping("/api/v1/depts")
public class DeptController {

    private final DeptService deptService;

    public DeptController(DeptService deptService) {
        this.deptService = deptService;
    }

    @GetMapping
    public ApiResponse<List<DeptResponse>> tree() {
        return ApiResponse.success(deptService.tree());
    }

    @PostMapping
    @PreAuthorize("hasAnyAuthority('user:create', 'batch:manage')")
    public ApiResponse<DeptResponse> create(
            @Valid @RequestBody DeptCreateRequest request,
            @AuthenticationPrincipal CurrentUser currentUser
    ) {
        return ApiResponse.success(deptService.create(request, currentUser));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyAuthority('user:create', 'batch:manage')")
    public ApiResponse<DeptResponse> update(
            @PathVariable Long id,
            @Valid @RequestBody DeptUpdateRequest request,
            @AuthenticationPrincipal CurrentUser currentUser
    ) {
        return ApiResponse.success(deptService.update(id, request, currentUser));
    }
}
