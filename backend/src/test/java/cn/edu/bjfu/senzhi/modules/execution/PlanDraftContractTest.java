package cn.edu.bjfu.senzhi.modules.execution;

import static org.assertj.core.api.Assertions.assertThat;
import java.math.BigDecimal;
import java.util.List;
import cn.edu.bjfu.senzhi.modules.execution.dto.PlanSiteDraftRequest;
import cn.edu.bjfu.senzhi.modules.execution.dto.SavePlanDraftRequest;
import cn.edu.bjfu.senzhi.modules.execution.entity.PlanSiteType;
import cn.edu.bjfu.senzhi.modules.execution.vo.PlanDraftView;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.*;

class PlanDraftContractTest {
    private static final ObjectMapper JSON = new ObjectMapper().findAndRegisterModules();
    private static ValidatorFactory factory;
    private static Validator validator;

    @BeforeAll static void openValidator() {
        factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }
    @AfterAll static void closeValidator() { factory.close(); }

    private static PlanSiteDraftRequest point(String code, String coordinates) throws Exception {
        return new PlanSiteDraftRequest(code, "site", PlanSiteType.POINT, 0,
                JSON.readTree("{\"type\":\"Point\",\"coordinates\":" + coordinates + "}"),
                true, new BigDecimal("50"), new BigDecimal("20"), 1, 0, null);
    }
    private static SavePlanDraftRequest draft(List<PlanSiteDraftRequest> sites) {
        return new SavePlanDraftRequest(0, JSON.createObjectNode(), JSON.createObjectNode(),
                JSON.createObjectNode(), sites);
    }

    @Test void emptyIncompleteDraftIsAllowedBeforePublish() {
        assertThat(validator.validate(draft(List.of()))).isEmpty();
    }
    @Test void pointWithValidWgs84CoordinateIsAccepted() throws Exception {
        assertThat(validator.validate(draft(List.of(point("A01", "[116.3,40.0]"))))).isEmpty();
    }
    @Test void reversedLatitudeAndOutOfRangeCoordinateAreRejected() throws Exception {
        assertThat(validator.validate(draft(List.of(point("A01", "[40.0,116.3]"))))).isNotEmpty();
    }
    @Test void duplicateSiteCodeIsRejected() throws Exception {
        assertThat(validator.validate(draft(List.of(point("A01", "[116,40]"),
                point("A01", "[117,40]"))))).isNotEmpty();
    }
    @Test void lineCannotBeMarkedAsRequiredGroundPoint() throws Exception {
        var line = new PlanSiteDraftRequest("L01", "line", PlanSiteType.LINE, 0,
                JSON.readTree("{\"type\":\"LineString\",\"coordinates\":[[116,40],[117,40]]}"),
                true, null, null, 0, 0, null);
        assertThat(validator.validate(draft(List.of(line)))).isNotEmpty();
    }
    @Test void absentDraftAndLargeBusinessIdSerializeWithoutNumberPrecisionLoss() throws Exception {
        var json = JSON.valueToTree(PlanDraftView.empty("9007199254740993"));
        assertThat(json.path("taskId").isTextual()).isTrue();
        assertThat(json.path("taskId").asText()).isEqualTo("9007199254740993");
        assertThat(json.path("planId").isNull()).isTrue();
        assertThat(json.path("lockVersion").asInt()).isZero();
        assertThat(json.path("sites").isArray()).isTrue();
        assertThat(json.path("sites").size()).isZero();
    }
    @Test void nullSiteElementIsRejected() {
        assertThat(validator.validate(draft(java.util.Arrays.asList((PlanSiteDraftRequest) null))))
                .isNotEmpty();
    }
    @Test void snapshotArrayIsRejected() {
        var request = new SavePlanDraftRequest(0, JSON.createArrayNode(), JSON.createObjectNode(),
                JSON.createObjectNode(), List.of());
        assertThat(validator.validate(request)).isNotEmpty();
    }
}
