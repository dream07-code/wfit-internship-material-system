package cn.wfit.internship.auth;

import java.security.Principal;
import java.util.Set;

public record CurrentUser(
        Long id,
        String username,
        String primaryRole,
        Long deptId,
        Long managedDeptId,
        Set<String> permissions
) implements Principal {

    @Override
    public String getName() {
        return username;
    }

    public boolean hasPermission(String permission) {
        return permissions != null && permissions.contains(permission);
    }

    public boolean isRole(String role) {
        return primaryRole != null && primaryRole.equals(role);
    }
}
