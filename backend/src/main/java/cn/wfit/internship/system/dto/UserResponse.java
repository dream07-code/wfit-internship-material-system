package cn.wfit.internship.system.dto;

import java.util.List;

public record UserResponse(
        Long id,
        String username,
        String realName,
        String phone,
        String studentNo,
        String employeeNo,
        String major,
        String className,
        Long deptId,
        String deptName,
        String status,
        List<String> roleCodes
) {
}
