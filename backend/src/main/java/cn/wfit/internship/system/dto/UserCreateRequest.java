package cn.wfit.internship.system.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.List;

public record UserCreateRequest(
        @NotBlank @Size(max = 64) String username,
        @NotBlank @Size(min = 6, max = 128) String password,
        @NotBlank @Size(max = 64) String realName,
        @Size(max = 20) String phone,
        @Size(max = 32) String studentNo,
        @Size(max = 32) String employeeNo,
        @Size(max = 128) String major,
        @Size(max = 64) String className,
        Long deptId,
        List<String> roleCodes
) {
}
