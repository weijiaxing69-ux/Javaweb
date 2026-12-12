package cn.edu.bjfu.senzhi.modules.identity.bootstrap;

import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

/** 显式启用 bootstrap-admin profile 时读取环境变量并创建首位超级管理员。 */
@Component
@Profile("bootstrap-admin")
public class SuperAdminBootstrapRunner implements CommandLineRunner {

    private final Environment environment;
    private final SuperAdminBootstrapService bootstrapService;

    public SuperAdminBootstrapRunner(
            Environment environment,
            SuperAdminBootstrapService bootstrapService) {
        this.environment = environment;
        this.bootstrapService = bootstrapService;
    }

    @Override
    public void run(String... args) {
        String username = required("SENZHI_BOOTSTRAP_ADMIN_USERNAME");
        String password = required("SENZHI_BOOTSTRAP_ADMIN_PASSWORD");
        String displayName = environment.getProperty(
                "SENZHI_BOOTSTRAP_ADMIN_DISPLAY_NAME", "系统管理员");

        boolean created = bootstrapService.createFirstSuperAdmin(
                username,
                password,
                displayName);

        // 不输出账号密码，避免凭据进入应用日志。
        System.out.println(created
                ? "首位超级管理员初始化完成。请停止应用并使用普通 profile 启动。"
                : "该账号已经是超级管理员，没有进行任何修改。请停止应用并使用普通 profile 启动。");
    }

    private String required(String name) {
        String value = environment.getProperty(name);
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("缺少初始化环境变量：" + name);
        }
        return value;
    }
}
