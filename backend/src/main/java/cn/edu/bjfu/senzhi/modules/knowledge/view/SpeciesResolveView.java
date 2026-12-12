package cn.edu.bjfu.senzhi.modules.knowledge.view;

import java.util.List;

/**
 * 外部名称解析结果。
 *
 * <p>matched=true 时 speciesId 是平台唯一外键；matched=false 时
 * matchType 为 NOT_FOUND 或 AMBIGUOUS，候选物种放在 candidates 中。</p>
 */
public record SpeciesResolveView(
    boolean matched,
    String speciesId,
    String nameZh,
    String scientificName,
    String matchType,
    String reviewStatus,
    List<SpeciesView> candidates
) {}
