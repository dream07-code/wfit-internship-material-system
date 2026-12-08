package cn.wfit.internship.material;

import cn.wfit.internship.material.dto.MaterialTypeConfigDto;
import org.springframework.stereotype.Component;

@Component
public class SubmissionStateMachine {

    public boolean canTransition(SubmissionState from, SubmissionState to,
                                 MaterialTypeConfigDto config) {
        if (from == null || to == null || from == to || config == null) {
            return false;
        }

        boolean requireCollegeReview = Boolean.TRUE.equals(config.requireCollegeReview());
        boolean requirePaperCheck = Boolean.TRUE.equals(config.requirePaperCheck());

        return switch (from) {
            case DRAFT -> to == SubmissionState.PENDING_TEACHER;
            case PENDING_TEACHER -> switch (to) {
                case RETURNED_BY_TEACHER -> true;
                case PENDING_COLLEGE -> requireCollegeReview;
                case PENDING_PAPER_CHECK -> !requireCollegeReview && requirePaperCheck;
                case ARCHIVED -> !requireCollegeReview && !requirePaperCheck;
                default -> false;
            };
            case RETURNED_BY_TEACHER -> to == SubmissionState.PENDING_TEACHER;
            case PENDING_COLLEGE -> switch (to) {
                case RETURNED_BY_COLLEGE -> true;
                case PENDING_PAPER_CHECK -> requirePaperCheck;
                case ARCHIVED -> !requirePaperCheck;
                default -> false;
            };
            case RETURNED_BY_COLLEGE -> to == SubmissionState.PENDING_TEACHER;
            case PENDING_PAPER_CHECK -> to == SubmissionState.PAPER_MISMATCH
                    || to == SubmissionState.ARCHIVED;
            case PAPER_MISMATCH -> to == SubmissionState.PENDING_TEACHER;
            case ARCHIVED -> false;
        };
    }
}
