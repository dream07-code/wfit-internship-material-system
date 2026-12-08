package cn.wfit.internship.material;

import cn.wfit.internship.material.dto.MaterialTypeConfigDto;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SubmissionStateMachineTest {

    private final SubmissionStateMachine stateMachine = new SubmissionStateMachine();

    private MaterialTypeConfigDto config(boolean requireCollegeReview, boolean requirePaperCheck) {
        return new MaterialTypeConfigDto(
                null,
                "TEST_MATERIAL",
                "测试材料",
                null,
                "ALL",
                "STUDENT",
                true,
                requireCollegeReview,
                requirePaperCheck,
                ".pdf",
                10485760L,
                1,
                "{}",
                "{}",
                null,
                null,
                0,
                "ACTIVE"
        );
    }

    @Test
    void onlyDocumentedTransitionsAreAllowed() {
        assertTrue(stateMachine.canTransition(
                SubmissionState.DRAFT, SubmissionState.PENDING_TEACHER, config(true, true)));
        assertTrue(stateMachine.canTransition(
                SubmissionState.PENDING_TEACHER, SubmissionState.RETURNED_BY_TEACHER, config(true, true)));
        assertTrue(stateMachine.canTransition(
                SubmissionState.RETURNED_BY_TEACHER, SubmissionState.PENDING_TEACHER, config(true, true)));
        assertTrue(stateMachine.canTransition(
                SubmissionState.PENDING_COLLEGE, SubmissionState.RETURNED_BY_COLLEGE, config(true, true)));
        assertTrue(stateMachine.canTransition(
                SubmissionState.RETURNED_BY_COLLEGE, SubmissionState.PENDING_TEACHER, config(true, true)));
        assertTrue(stateMachine.canTransition(
                SubmissionState.PENDING_PAPER_CHECK, SubmissionState.PAPER_MISMATCH, config(true, true)));
        assertTrue(stateMachine.canTransition(
                SubmissionState.PAPER_MISMATCH, SubmissionState.PENDING_TEACHER, config(true, true)));

        assertTrue(stateMachine.canTransition(
                SubmissionState.PENDING_TEACHER, SubmissionState.PENDING_COLLEGE, config(true, true)));
        assertTrue(stateMachine.canTransition(
                SubmissionState.PENDING_COLLEGE, SubmissionState.PENDING_PAPER_CHECK, config(true, true)));
        assertTrue(stateMachine.canTransition(
                SubmissionState.PENDING_PAPER_CHECK, SubmissionState.ARCHIVED, config(true, true)));

        assertTrue(stateMachine.canTransition(
                SubmissionState.PENDING_TEACHER, SubmissionState.PENDING_PAPER_CHECK, config(false, true)));
        assertTrue(stateMachine.canTransition(
                SubmissionState.PENDING_TEACHER, SubmissionState.ARCHIVED, config(false, false)));
        assertTrue(stateMachine.canTransition(
                SubmissionState.PENDING_COLLEGE, SubmissionState.ARCHIVED, config(true, false)));

        assertFalse(stateMachine.canTransition(
                SubmissionState.DRAFT, SubmissionState.ARCHIVED, config(false, false)));
        assertFalse(stateMachine.canTransition(
                SubmissionState.PENDING_TEACHER, SubmissionState.ARCHIVED, config(true, true)));
        assertFalse(stateMachine.canTransition(
                SubmissionState.ARCHIVED, SubmissionState.PENDING_TEACHER, config(false, false)));
        assertFalse(stateMachine.canTransition(
                SubmissionState.PENDING_COLLEGE, SubmissionState.PENDING_COLLEGE, config(true, true)));
        assertFalse(stateMachine.canTransition(
                SubmissionState.PENDING_PAPER_CHECK, SubmissionState.PENDING_TEACHER, config(true, true)));
    }
}
