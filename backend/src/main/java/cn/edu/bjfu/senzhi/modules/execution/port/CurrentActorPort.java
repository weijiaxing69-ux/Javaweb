package cn.edu.bjfu.senzhi.modules.execution.port;

/** Supplies the authenticated actor from the server-side identity/session service. */
public interface CurrentActorPort {
    long currentUserId();
}
