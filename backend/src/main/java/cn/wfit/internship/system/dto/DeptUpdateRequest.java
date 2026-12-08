package cn.wfit.internship.system.dto;

import jakarta.validation.constraints.Size;

public record DeptUpdateRequest(
        Long parentId,
        @Size(max = 64) String deptCode,
        @Size(max = 128) String deptName,
        @Size(max = 16) String deptType,
        Integer sortOrder,
        String status
) {
}
