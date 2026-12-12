package cn.edu.bjfu.senzhi.modules.identity.vo;

import java.util.*;

public record UserVO(
                Long id,
                String username,
                String displayName,
                String email,
                List<String> roleCodes) {
}
