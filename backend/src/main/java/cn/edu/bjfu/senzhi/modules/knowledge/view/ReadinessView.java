package cn.edu.bjfu.senzhi.modules.knowledge.view;

/** 知识模块健康检查响应。 */
public record ReadinessView(String module, String database) {
    public static ReadinessView up() {
        return new ReadinessView("knowledge", "UP");
    }
}
