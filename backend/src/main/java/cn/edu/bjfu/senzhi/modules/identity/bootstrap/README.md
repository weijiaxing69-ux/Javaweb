# 首位超级管理员初始化

此流程仅用于数据库首次部署。它使用独立的 `bootstrap-admin` Spring profile；普通的 `local` / `scaffold` 启动和公开注册接口不会创建或提升管理员账号。

1. 确认已执行 `database/schema/03_基础角色种子.sql`，其中包含 `SUPER_ADMIN` 角色。
2. 在 PowerShell 当前终端设置初始化凭据（不要写入项目文件或提交到 Git）：

   ```powershell
   $env:SENZHI_BOOTSTRAP_ADMIN_USERNAME = '你选择的管理员账号'
   $env:SENZHI_BOOTSTRAP_ADMIN_PASSWORD = '你自己生成的至少12位强密码'
   $env:SENZHI_BOOTSTRAP_ADMIN_DISPLAY_NAME = '系统管理员'
   ```

3. 仅这一次使用两个 profile 启动：

   ```powershell
   cd backend
   mvn spring-boot:run "-Dspring-boot.run.profiles=local,bootstrap-admin"
   ```

4. 看到初始化完成后按 `Ctrl+C` 停止进程，再清除环境变量并按正常方式启动：

   ```powershell
   Remove-Item Env:SENZHI_BOOTSTRAP_ADMIN_USERNAME
   Remove-Item Env:SENZHI_BOOTSTRAP_ADMIN_PASSWORD
   Remove-Item Env:SENZHI_BOOTSTRAP_ADMIN_DISPLAY_NAME
   mvn spring-boot:run "-Dspring-boot.run.profiles=local"
   ```

初始化器不会打印密码；如果同名账号已存在但不是超级管理员，会停止且不会升级该账号。初始化成功后不要再启用 `bootstrap-admin` profile。
