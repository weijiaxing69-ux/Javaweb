package cn.edu.bjfu.senzhi.modules.knowledge.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import cn.edu.bjfu.senzhi.common.api.ApiException;
import cn.edu.bjfu.senzhi.modules.knowledge.entity.Species;
import cn.edu.bjfu.senzhi.modules.knowledge.mapper.KnowledgeMapper;
import cn.edu.bjfu.senzhi.modules.knowledge.view.SpeciesResolveView;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.support.TransactionTemplate;

/** 物种外部名称解析约定：学名优先、中文名精确匹配、重名返回候选。 */
class KnowledgeServiceResolveTest {
    private KnowledgeMapper db;
    private KnowledgeService service;

    @BeforeEach
    void setUp() {
        db = mock(KnowledgeMapper.class);
        service = new KnowledgeService(db, mock(KnowledgeSupport.class), mock(GraphService.class),
            mock(ChatService.class), mock(KnowledgeAudit.class), mock(TransactionTemplate.class));
    }

    @Test
    void scientificNameHasPriorityAndIgnoresCase() {
        when(db.findApprovedSpeciesByScientificName("ailuropoda MELANOLEUCA"))
            .thenReturn(species(1L, "大熊猫", "Ailuropoda melanoleuca"));
        when(db.findApprovedSpeciesByNameZh("熊猫")).thenReturn(List.of(
            species(2L, "熊猫", "Ailuropoda melanoleuca")));

        SpeciesResolveView result = service.resolveSpecies("ailuropoda MELANOLEUCA", "熊猫");

        assertTrue(result.matched());
        assertEquals("1", result.speciesId());
        assertEquals("SCIENTIFIC_NAME", result.matchType());
        assertTrue(result.candidates().isEmpty());
    }

    @Test
    void uniqueChineseNameFallsBackToChineseMatch() {
        when(db.findApprovedSpeciesByScientificName("Unknown species")).thenReturn(null);
        when(db.findApprovedSpeciesByNameZh("朱鹮")).thenReturn(List.of(
            species(1L, "朱鹮", "Nipponia nippon")));

        SpeciesResolveView result = service.resolveSpecies("Unknown species", "朱鹮");

        assertTrue(result.matched());
        assertEquals("1", result.speciesId());
        assertEquals("CHINESE_NAME", result.matchType());
    }

    @Test
    void ambiguousChineseNameReturnsCandidatesInsteadOfGuessing() {
        when(db.findApprovedSpeciesByNameZh("大熊猫")).thenReturn(List.of(
            species(1L, "大熊猫", "Ailuropoda melanoleuca"),
            species(2L, "大熊猫", "Ailuropoda melanoleuca (captive)")));

        SpeciesResolveView result = service.resolveSpecies(null, "大熊猫");

        assertFalse(result.matched());
        assertEquals("AMBIGUOUS", result.matchType());
        assertEquals(2, result.candidates().size());
    }

    @Test
    void unknownNameReturnsNotFoundAndBlankInputIsRejected() {
        when(db.findApprovedSpeciesByScientificName("Not A Species")).thenReturn(null);
        SpeciesResolveView result = service.resolveSpecies("Not A Species", null);
        assertFalse(result.matched());
        assertEquals("NOT_FOUND", result.matchType());

        ApiException error = assertThrows(ApiException.class, () -> service.resolveSpecies(" ", null));
        assertEquals(400, error.status);
    }

    private static Species species(long id, String nameZh, String scientificName) {
        Species row = new Species();
        row.setId(id);
        row.setNameZh(nameZh);
        row.setScientificName(scientificName);
        row.setReviewStatus("APPROVED");
        return row;
    }
}
