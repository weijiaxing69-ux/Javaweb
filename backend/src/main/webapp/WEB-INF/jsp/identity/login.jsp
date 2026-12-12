<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
  <%@ taglib prefix="c" uri="jakarta.tags.core" %>

    <!DOCTYPE html>
    <html lang="zh-CN">

    <head>
      <meta charset="UTF-8">
      <title>森知平台登录</title>
    </head>

    <body>
      <h1>登录</h1>

      <p>
        <c:out value="${error}" />
      </p>

      <form action="${pageContext.request.contextPath}/account/login" method="post">

        <label>
          账号：
          <input type="text" name="username" required>
        </label>
        <br>

        <label>
          密码：
          <input type="password" name="password" required>
        </label>
        <br>

        <button type="submit">登录</button>
      </form>
    </body>

    </html>