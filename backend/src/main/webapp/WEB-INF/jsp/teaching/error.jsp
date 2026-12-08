<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%-- CSRF 令牌校验失败时由 TeachingController.forbidden() 返回此页，HTTP 状态为 403。 --%>
<!doctype html>
<html lang="zh-CN">
<head>
<meta charset="UTF-8">
<title>请求被拒绝</title>
<style>
body{font-family:system-ui,"Microsoft YaHei",sans-serif;max-width:680px;margin:48px auto;padding:0 16px;line-height:1.6;color:#1f2933}
h1{color:#b42318}
a.button{display:inline-block;padding:8px 16px;border-radius:6px;background:#e2e8f0;color:#1f2933;text-decoration:none}
</style>
</head>
<body>
<h1>请求被拒绝</h1>
<p><c:out value="${message}" default="表单校验失败，请返回后重试。" /></p>
<a class="button" href="${pageContext.request.contextPath}/teaching/jsp">返回 JSP 示例</a>
</body>
</html>
