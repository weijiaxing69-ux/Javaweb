<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<%--
  编辑页：通过 note.id 提交 POST 到 /teaching/jsp/notes/{id}。
  formTitle/formContent/formAuthor 是校验失败后的回填值；
  用 ne null 判断，而不是 empty，这样用户主动清空字段时仍保持为空。
--%>
<!doctype html>
<html lang="zh-CN">
<head>
<meta charset="UTF-8">
<title>编辑演示备注</title>
<style>
body{font-family:system-ui,"Microsoft YaHei",sans-serif;max-width:760px;margin:24px auto;padding:0 16px;line-height:1.6;color:#1f2933}
h1{color:#1f4e3d}
form{margin:16px 0;padding:16px;border:1px solid #cbd5e1;border-radius:8px;background:#f8fafc}
label{display:block;margin:10px 0}
input,textarea{width:100%;padding:8px;border:1px solid #94a3b8;border-radius:6px;box-sizing:border-box}
button{padding:8px 16px;border:0;border-radius:6px;background:#1f6f54;color:#fff;cursor:pointer}
a.button{display:inline-block;margin-left:8px;padding:8px 16px;border-radius:6px;background:#e2e8f0;color:#1f2933;text-decoration:none}
.error{color:#991b1b;background:#fee2e2;padding:8px;border-radius:6px}
.hint{color:#475569;font-size:14px}
</style>
</head>
<body>
<h1>编辑演示备注</h1>
<c:choose>
  <c:when test="${empty note}">
    <p class="error">演示备注不存在或已被删除。</p>
    <a class="button" href="${pageContext.request.contextPath}/teaching/jsp">返回列表</a>
  </c:when>
  <c:otherwise>
    <c:set var="titleValue" value="${formTitle ne null ? formTitle : note.title}" />
    <c:set var="contentValue" value="${formContent ne null ? formContent : note.content}" />
    <c:set var="authorValue" value="${formAuthor ne null ? formAuthor : note.author}" />
    <c:if test="${not empty errors}">
      <ul class="error">
        <c:forEach var="item" items="${errors}"><li><c:out value="${item}"/></li></c:forEach>
      </ul>
    </c:if>
    <p class="hint">最近更新时间：<c:out value="${note.updatedAt}" /></p>
    <form action="${pageContext.request.contextPath}/teaching/jsp/notes/${note.id}" method="post">
      <input type="hidden" name="formToken" value="${fn:escapeXml(formToken)}" />
      <label>标题 <input name="title" required maxlength="80" value="${fn:escapeXml(titleValue)}" /></label>
      <label>作者 <input name="author" maxlength="40" value="${fn:escapeXml(authorValue)}" /></label>
      <label>内容 <textarea name="content" required rows="8" maxlength="2000">${fn:escapeXml(contentValue)}</textarea></label>
      <button type="submit">保存修改</button>
      <a class="button" href="${pageContext.request.contextPath}/teaching/jsp">取消</a>
    </form>
  </c:otherwise>
</c:choose>
</body>
</html>
