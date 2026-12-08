package cn.wfit.internship.auth.dto;

import java.util.Set;

public record UserProfileResponse(
        Long id,
        String username,
        String realName,
        String primaryRole,
        Long deptId,
        Long managedDeptId,
        Set<String> permissions
) {
}
