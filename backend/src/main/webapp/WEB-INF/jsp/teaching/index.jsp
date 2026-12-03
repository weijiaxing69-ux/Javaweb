<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<!doctype html><html lang="zh-CN"><head><meta charset="UTF-8"><title>课程基础示例</title></head>
<body><h1><c:out value="${message}" /></h1>
<p>Servlet、Session、Cookie 与 JSP 的基础示例。正式业务列表和编辑页面待开发。</p>
<form action="${pageContext.request.contextPath}/teaching/servlet/echo" method="post">
<label>演示备注 <input name="note" required maxlength="200"></label><button type="submit">保存到演示会话</button>
</form><p>当前会话备注：<c:out value="${sessionScope.teachingNote}" default="尚未填写" /></p></body></html>
