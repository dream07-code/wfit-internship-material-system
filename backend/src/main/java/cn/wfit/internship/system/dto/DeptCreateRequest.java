package cn.wfit.internship.system.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record DeptCreateRequest(
        Long parentId,
        @NotBlank @Size(max = 64) String deptCode,
        @NotBlank @Size(max = 128) String deptName,
        @NotBlank @Size(max = 16) String deptType,
        Integer sortOrder
) {
}
