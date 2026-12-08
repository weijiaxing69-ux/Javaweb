package cn.edu.bjfu.senzhi.modules.knowledge.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import cn.edu.bjfu.senzhi.common.api.ApiException;
import cn.edu.bjfu.senzhi.modules.knowledge.entity.Species;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** KnowledgeSupport 的纯单元测试：分页、校验、时间/ID 转换、图片定位。 */
class KnowledgeSupportTest {
    private final KnowledgeSupport support = new KnowledgeSupport(new ObjectMapper());

    @Test
    void idAndTimeAreFormattedForJavaScript() {
        assertEquals("42", KnowledgeSupport.idText(42L));
        assertNull(KnowledgeSupport.idText(null));
        assertEquals("2026-12-08T19:30:15+08:00",
            KnowledgeSupport.timeText(LocalDateTime.of(2026, 12, 8, 19, 30, 15)));
        assertNull(KnowledgeSupport.timeText(null));
    }

    @Test
    void blankInputIsNormalizedAndRequiredRejectsIt() {
        assertEquals("大熊猫", KnowledgeSupport.normalize("  大熊猫  "));
        assertNull(KnowledgeSupport.normalize("   "));
        ApiException error = assertThrows(ApiException.class,
            () -> KnowledgeSupport.required("  ", "中文名"));
        assertEquals(400, error.status);
        assertTrue(error.getMessage().contains("中文名"));
    }

    @Test
    void lengthAndEnumValidationRejectInvalidValues() {
        assertEquals("短文本", KnowledgeSupport.limited(" 短文本 ", "简介", 10));
        assertThrows(ApiException.class,
            () -> KnowledgeSupport.limited("123456", "简介", 5));
        assertEquals("ANIMAL", KnowledgeSupport.oneOf("ANIMAL", Set.of("ANIMAL", "PLANT"), "类别无效"));
        assertThrows(ApiException.class,
            () -> KnowledgeSupport.oneOf("OTHER", Set.of("ANIMAL", "PLANT"), "类别无效"));
    }

    @Test
    void pagingWindowAndLastPageAreCorrected() {
        assertEquals(new KnowledgeSupport.PageWindow(2, 20), KnowledgeSupport.page(2, 20));
        assertThrows(ApiException.class, () -> KnowledgeSupport.page(0, 20));
        assertThrows(ApiException.class, () -> KnowledgeSupport.page(1, 101));
        assertEquals(1, KnowledgeSupport.validPage(0, new KnowledgeSupport.PageWindow(3, 20)));
        assertEquals(2, KnowledgeSupport.validPage(21, new KnowledgeSupport.PageWindow(5, 20)));
    }

    @Test
    void scientificNameBecomesImageSlug() {
        assertEquals("ailuropoda-melanoleuca", KnowledgeSupport.slug("Ailuropoda melanoleuca"));
        assertEquals("taxus-chinensis", KnowledgeSupport.slug("  Taxus chinensis  "));
        assertThrows(ApiException.class, () -> KnowledgeSupport.slug("  "));
    }

    @Test
    void localSpeciesImageIsFoundByScientificName() {
        assertTrue(support.speciesImageResource("Ailuropoda melanoleuca").exists());
        assertNull(support.speciesImageResource("Not A Real Species"));
        assertNull(support.speciesImageResource(null));

        Species species = new Species();
        species.setId(6L);
        species.setScientificName("Ailuropoda melanoleuca");
        assertEquals("/api/knowledge/species/6/image", support.speciesImageUrl(species));
    }

    @Test
    void auditSnapshotIsSerializedAsJson() {
        String json = support.encode(Map.of("name", "大熊猫"));
        assertTrue(json.contains("大熊猫"));
        assertNull(support.encode(null));
    }
}
