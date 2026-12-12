package cn.edu.bjfu.senzhi.modules.knowledge.view;

import java.util.List;

/** 物种关系图响应：中心物种、中心节点 ID、节点列表和边列表。 */
public record GraphView(
    SpeciesView species,
    String entityId,
    List<EntityView> nodes,
    List<RelationView> edges
) {}
