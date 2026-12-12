package cn.edu.bjfu.senzhi.modules.recognition.dto;

import jakarta.validation.constraints.NotEmpty;
import java.util.List;

public record BatchIdsRequest(@NotEmpty(message = "请选择要删除的数据") List<String> ids) {
}
