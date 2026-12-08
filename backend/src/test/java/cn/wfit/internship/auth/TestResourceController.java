package cn.wfit.internship.auth;

import cn.wfit.internship.common.api.ApiResponse;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class TestResourceController {

    private final DataScopeGuard dataScopeGuard;

    public TestResourceController(DataScopeGuard dataScopeGuard) {
        this.dataScopeGuard = dataScopeGuard;
    }

    @GetMapping("/test/students/{studentId}")
    public ApiResponse<Void> student(@AuthenticationPrincipal CurrentUser currentUser,
                                     @PathVariable long studentId) {
        dataScopeGuard.assertStudentAccess(currentUser, studentId);
        return ApiResponse.success(null);
    }

    @GetMapping("/test/depts/{deptId}")
    public ApiResponse<Void> dept(@AuthenticationPrincipal CurrentUser currentUser,
                                  @PathVariable long deptId) {
        dataScopeGuard.assertDeptAccess(currentUser, deptId);
        return ApiResponse.success(null);
    }
}
