package cn.edu.bjfu.senzhi.modules.recognition.vo;

import java.util.List;

public record BatchDeleteResult(int successCount, List<Failure> failures) {

    public BatchDeleteResult {
        failures = failures == null ? List.of() : List.copyOf(failures);
    }

    public record Failure(String id, String code, String message) {
    }
}
