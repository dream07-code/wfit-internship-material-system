package cn.wfit.internship.system.dto;

import java.util.List;

public record DeptResponse(
        Long id,
        Long parentId,
        String deptCode,
        String deptName,
        String deptType,
        Integer sortOrder,
        String status,
        List<DeptResponse> children
) {
}
