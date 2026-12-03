package cn.edu.bjfu.senzhi.modules.execution;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;
import cn.edu.bjfu.senzhi.modules.execution.dto.PlanSiteDraftRequest;
import cn.edu.bjfu.senzhi.modules.execution.dto.SavePlanDraftRequest;
import cn.edu.bjfu.senzhi.modules.execution.exception.PlanDraftException;
import cn.edu.bjfu.senzhi.modules.execution.port.PlanAccessPort;
import cn.edu.bjfu.senzhi.modules.execution.service.PlanDraftService;
import com.fasterxml.jackson.databind.ObjectMapper;

/** Opt-in schema and transactional persistence checks; normal tests do not need a developer database. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@ActiveProfiles("local")
@EnabledIfEnvironmentVariable(named = "SENZHI_DB_TESTS", matches = "1")
@Import(ExecutionDatabaseIntegrationTest.AccessConfig.class)
class ExecutionDatabaseIntegrationTest {
    @Autowired JdbcTemplate jdbc;
    @Autowired PlanDraftService planDraftService;
    @Autowired ObjectMapper objectMapper;

    @Test void mysqlAndExecutionSchemaAreReady() {
        assertThat(jdbc.queryForObject("SELECT @@version", String.class)).startsWith("8.");
        for (String table : List.of("task_plan", "plan_site", "field_execution", "position_record",
                "arrival_check", "field_exception", "task_submission", "task_acceptance", "flight_record")) {
            Integer count = jdbc.queryForObject(
                    "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema=DATABASE() "
                    + "AND table_name=? AND table_type='BASE TABLE'", Integer.class, table);
            assertThat(count).as(table).isEqualTo(1);
        }
        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM information_schema.table_constraints WHERE table_schema=DATABASE() "
                + "AND table_name='task_plan' AND constraint_name='ck_task_plan_status'",
                Integer.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM v_execution_progress", Integer.class))
                .isNotNull();
    }

    @Test @Transactional void draftMapperReadsAndAtomicallyReplacesJsonAndSites() throws Exception {
        String taskIdText = Long.toString(createTaskFixture());
        var point = new PlanSiteDraftRequest("P01", "North ridge",
                cn.edu.bjfu.senzhi.modules.execution.entity.PlanSiteType.POINT, 0,
                objectMapper.readTree("{\"type\":\"Point\",\"coordinates\":[116.3,40.0]}"),
                true, new BigDecimal("50"), new BigDecimal("30"), 1, 0, "Check the ridge.");
        var firstRequest = new SavePlanDraftRequest(0, objectMapper.readTree("{\"areaVersion\":1}"),
                objectMapper.readTree("{\"minPhotos\":1}"), objectMapper.readTree("{\"label\":\"test\"}"),
                List.of(point));

        var first = planDraftService.saveDraft(taskIdText, firstRequest);
        assertThat(first.lockVersion()).isEqualTo(1);
        assertThat(first.sites()).hasSize(1);
        assertThat(first.sites().get(0).geometry().path("coordinates").get(0).asDouble()).isEqualTo(116.3);

        var changedPoint = new PlanSiteDraftRequest("P02", "South ridge",
                cn.edu.bjfu.senzhi.modules.execution.entity.PlanSiteType.POINT, 0,
                objectMapper.readTree("{\"type\":\"Point\",\"coordinates\":[117.1,40.2]}"),
                true, new BigDecimal("60"), new BigDecimal("25"), 2, 0, null);
        var secondRequest = new SavePlanDraftRequest(1, objectMapper.readTree("{\"areaVersion\":2}"),
                objectMapper.readTree("{\"minPhotos\":2}"), objectMapper.readTree("{\"label\":\"updated\"}"),
                List.of(changedPoint));
        var second = planDraftService.saveDraft(taskIdText, secondRequest);

        assertThat(second.planId()).isEqualTo(first.planId());
        assertThat(second.versionNo()).isEqualTo(first.versionNo());
        assertThat(second.lockVersion()).isEqualTo(2);
        assertThat(second.areaSnapshot().path("areaVersion").asInt()).isEqualTo(2);
        assertThat(second.sites()).extracting(site -> site.code()).containsExactly("P02");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM plan_site WHERE plan_id = ?",
                Integer.class, Long.valueOf(first.planId()))).isEqualTo(1);

        assertThatThrownBy(() -> planDraftService.saveDraft(taskIdText, firstRequest))
                .isInstanceOf(PlanDraftException.class)
                .extracting(error -> ((PlanDraftException) error).getStatus())
                .isEqualTo(org.springframework.http.HttpStatus.CONFLICT);
    }

    private long createTaskFixture() {
        String suffix = Long.toUnsignedString(System.nanoTime());
        jdbc.update("INSERT INTO sys_user (username, password_hash, display_name) VALUES (?, ?, ?)",
                "plan-test-" + suffix, "test-only-placeholder", "Plan integration test");
        long userId = jdbc.queryForObject("SELECT LAST_INSERT_ID()", Long.class);

        jdbc.update("INSERT INTO organization (name, created_by) VALUES (?, ?)",
                "Plan test organization " + suffix, userId);
        long organizationId = jdbc.queryForObject("SELECT LAST_INSERT_ID()", Long.class);

        jdbc.update("INSERT INTO project (organization_id, manager_id, name) VALUES (?, ?, ?)",
                organizationId, userId, "Plan test project " + suffix);
        long projectId = jdbc.queryForObject("SELECT LAST_INSERT_ID()", Long.class);

        jdbc.update("INSERT INTO work_area (organization_id, manager_id, name, habitat, admin_region, "
                        + "center_longitude, center_latitude, boundary) VALUES (?, ?, ?, ?, ?, ?, ?, CAST(? AS JSON))",
                organizationId, userId, "Plan test area " + suffix, "test habitat", "test region",
                new BigDecimal("116.3000000"), new BigDecimal("40.0000000"),
                "{\"type\":\"Polygon\",\"coordinates\":[[[116,39],[117,39],[117,41],[116,41],[116,39]]]} ");
        long workAreaId = jdbc.queryForObject("SELECT LAST_INSERT_ID()", Long.class);

        jdbc.update("INSERT INTO field_task (project_id, work_area_id, leader_id, task_no, name, method, "
                        + "starts_at, ends_at, objective) VALUES (?, ?, ?, ?, ?, 'GROUND', ?, ?, ?)",
                projectId, workAreaId, userId, "PLAN-TEST-" + suffix, "Plan integration task",
                java.sql.Timestamp.valueOf(java.time.LocalDateTime.now().minusHours(1)),
                java.sql.Timestamp.valueOf(java.time.LocalDateTime.now().plusHours(1)), "Test plan persistence.");
        return jdbc.queryForObject("SELECT LAST_INSERT_ID()", Long.class);
    }

    @TestConfiguration static class AccessConfig {
        @Bean PlanAccessPort testPlanAccessPort() {
            return new PlanAccessPort() {
                @Override public void requireCanReadPlan(String taskId) { }
                @Override public void requireCanEditPlan(String taskId) { }
            };
        }
    }
}
