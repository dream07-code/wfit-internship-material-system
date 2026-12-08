package cn.wfit.internship.material;

import cn.wfit.internship.common.api.ApiResponse;
import cn.wfit.internship.common.api.PageResponse;
import cn.wfit.internship.auth.CurrentUser;
import cn.wfit.internship.common.audit.OperationLogService;
import cn.wfit.internship.material.dto.MaterialTypeConfigDto;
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
@RequestMapping("/api/v1/material-types")
public class MaterialTypeController {

    private final MaterialTypeService materialTypeService;
    private final org.springframework.jdbc.core.JdbcTemplate jdbcTemplate;

    public MaterialTypeController(MaterialTypeService materialTypeService,
                                  org.springframework.jdbc.core.JdbcTemplate jdbcTemplate) {
        this.materialTypeService = materialTypeService;
        this.jdbcTemplate = jdbcTemplate;
    }

    @GetMapping
    public ApiResponse<PageResponse<MaterialTypeConfigDto>> list(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "50") int pageSize
    ) {
        return ApiResponse.success(materialTypeService.list(page, pageSize));
    }

    @GetMapping("/{id}")
    public ApiResponse<MaterialTypeConfigDto> get(@PathVariable Long id) {
        return ApiResponse.success(materialTypeService.find(id));
    }

    @PostMapping
    @PreAuthorize("hasAuthority('material-type:manage')")
    public ApiResponse<MaterialTypeConfigDto> create(
            @RequestBody MaterialTypeConfigDto request,
            @AuthenticationPrincipal CurrentUser currentUser
    ) {
        MaterialTypeConfigDto created = materialTypeService.create(request);
        OperationLogService.record(jdbcTemplate, currentUser.id(), "MATERIAL_TYPE_CREATE",
                "MATERIAL_TYPE", created.id(), null, request);
        return ApiResponse.success(created);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('material-type:manage')")
    public ApiResponse<MaterialTypeConfigDto> update(
            @PathVariable Long id,
            @RequestBody MaterialTypeConfigDto request,
            @AuthenticationPrincipal CurrentUser currentUser
    ) {
        MaterialTypeConfigDto existing = materialTypeService.find(id);
        MaterialTypeConfigDto updated = materialTypeService.update(id, request);
        OperationLogService.record(jdbcTemplate, currentUser.id(), "MATERIAL_TYPE_UPDATE",
                "MATERIAL_TYPE", id, existing, request);
        return ApiResponse.success(updated);
    }
}
