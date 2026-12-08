package cn.wfit.internship.material.dto;

import java.time.LocalDateTime;

public record MaterialTypeConfigDto(
        Long id,
        String materialCode,
        String materialName,
        String description,
        String applicableInternTypes,
        String submitterRole,
        Boolean required,
        Boolean requireCollegeReview,
        Boolean requirePaperCheck,
        String allowedExtensions,
        Long maxFileSize,
        Integer maxFileCount,
        String formSchema,
        String validationRules,
        String templatePath,
        LocalDateTime deadlineAt,
        Integer sortOrder,
        String status
) {
}
