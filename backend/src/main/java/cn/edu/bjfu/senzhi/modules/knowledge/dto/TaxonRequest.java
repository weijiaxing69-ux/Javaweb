package cn.edu.bjfu.senzhi.modules.knowledge.dto;

/**
 * 分类新建/修改请求。
 *
 * <p>id 由路径参数提供，请求体不包含 ID；parentId 为 null 表示根节点。</p>
 */
public record TaxonRequest(
    Long parentId,
    String nameZh,
    String scientificName,
    String rankCode,
    String source,
    Integer sortNo
) {}
