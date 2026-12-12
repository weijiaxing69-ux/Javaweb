package cn.edu.bjfu.senzhi.modules.recognition.security;

import java.util.Set;

public record CurrentUser(long userId, Long organizationId, Set<String> roles) {

    public CurrentUser {
        roles = roles == null ? Set.of() : Set.copyOf(roles);
    }

    public boolean isOwner(long ownerId) {
        return userId == ownerId;
    }
}
