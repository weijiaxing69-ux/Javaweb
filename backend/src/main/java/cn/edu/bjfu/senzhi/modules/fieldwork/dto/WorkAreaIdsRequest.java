package cn.edu.bjfu.senzhi.modules.fieldwork.dto;

import java.util.List;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Positive;

public record WorkAreaIdsRequest(@NotEmpty List<@Positive Long> workAreaIds) { }
