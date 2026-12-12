package cn.edu.bjfu.senzhi.modules.recognition.criteria;

import java.time.LocalDateTime;

public record ObservationCriteria(
        long userId,
        Long organizationId,
        String status,
        Long speciesId,
        LocalDateTime observedFrom,
        LocalDateTime observedTo,
        boolean organizationOnly,
        int offset) {
}
