package cn.wfit.internship.internship;

import cn.wfit.internship.auth.CurrentUser;
import cn.wfit.internship.common.api.ApiResponse;
import cn.wfit.internship.common.api.PageResponse;
import cn.wfit.internship.internship.dto.BatchCreateRequest;
import cn.wfit.internship.internship.dto.BatchResponse;
import cn.wfit.internship.internship.dto.BatchUpdateRequest;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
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
@RequestMapping("/api/v1/batches")
public class BatchController {

    private final BatchService batchService;

    public BatchController(BatchService batchService) {
        this.batchService = batchService;
    }

    @GetMapping
    public ApiResponse<PageResponse<BatchResponse>> list(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int pageSize,
            @AuthenticationPrincipal CurrentUser currentUser
    ) {
        return ApiResponse.success(batchService.list(page, pageSize, currentUser));
    }

    @GetMapping("/{id}")
    public ApiResponse<BatchResponse> get(@PathVariable Long id) {
        return ApiResponse.success(batchService.find(id));
    }

    @PostMapping
    @PreAuthorize("hasAuthority('batch:manage')")
    public ApiResponse<BatchResponse> create(
            @Valid @RequestBody BatchCreateRequest request,
            @AuthenticationPrincipal CurrentUser currentUser
    ) {
        return ApiResponse.success(batchService.create(request, currentUser));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('batch:manage')")
    public ApiResponse<BatchResponse> update(
            @PathVariable Long id,
            @Valid @RequestBody BatchUpdateRequest request,
            @AuthenticationPrincipal CurrentUser currentUser
    ) {
        return ApiResponse.success(batchService.update(id, request, currentUser));
    }
}
