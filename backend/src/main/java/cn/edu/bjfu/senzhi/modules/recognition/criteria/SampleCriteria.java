package cn.edu.bjfu.senzhi.modules.recognition.criteria;

public record SampleCriteria(
        long userId,
        Long organizationId,
        Long speciesId,
        String mediaType,
        String reviewStatus,
        boolean unidentifiedOnly,
        boolean organizationOnly,
        int offset) {
}
