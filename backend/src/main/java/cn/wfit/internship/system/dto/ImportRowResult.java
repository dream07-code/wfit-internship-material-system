package cn.wfit.internship.system.dto;

public record ImportRowResult(
        int rowNumber,
        boolean success,
        String username,
        String message
) {
}
