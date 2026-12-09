package cn.wfit.internship.material;

import cn.wfit.internship.auth.CurrentUser;
import cn.wfit.internship.auth.DataScopeGuard;
import cn.wfit.internship.internship.BatchService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class SubmissionSqlRegressionTest {

    @Test
    void listSqlSeparatesScopeParameterFromOrderBy() {
        JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
        when(jdbcTemplate.queryForObject(anyString(), org.mockito.ArgumentMatchers.eq(Long.class), any(Object[].class)))
                .thenReturn(1L);
        when(jdbcTemplate.query(anyString(), any(RowMapper.class), any(Object[].class)))
                .thenReturn(List.of());

        SubmissionService service = new SubmissionService(
                jdbcTemplate,
                new ObjectMapper(),
                mock(MaterialTypeService.class),
                mock(BatchService.class),
                mock(SubmissionStateMachine.class),
                mock(VersionService.class),
                mock(DataScopeGuard.class)
        );

        service.list(1, 20, new CurrentUser(1L, "student01", "STUDENT", 1L, null, Set.of()));

        ArgumentCaptor<String> sqlCaptor = ArgumentCaptor.forClass(String.class);
        org.mockito.Mockito.verify(jdbcTemplate).query(sqlCaptor.capture(), any(RowMapper.class), any(Object[].class));
        assertThat(sqlCaptor.getValue()).contains("? ORDER BY");
        assertThat(sqlCaptor.getValue()).doesNotContain("?ORDER BY");
    }
}