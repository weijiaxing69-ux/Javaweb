package cn.edu.bjfu.senzhi.modules.knowledge.dto;

/**
 * 物种新建/修改请求。
 *
 * <p>审核页面只提交 reviewStatus，此时其余内容字段为 null；
 * Service 会把这种请求识别为“只改审核状态”。</p>
 */
public record SpeciesRequest(
    Long taxonId,
    String nameZh,
    String scientificName,
    String category,
    String habitat,
    String morphology,
    String introduction,
    String source,
    String protectionLevel,
    String reviewStatus
) {}
