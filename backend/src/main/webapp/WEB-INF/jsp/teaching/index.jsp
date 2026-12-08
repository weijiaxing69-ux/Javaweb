<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<%--
  课程示例首页。
  JSP 本身是 Servlet：第一次访问时由容器翻译成 Java 再编译执行。
  这里用 JSTL 的 c:forEach 渲染 JavaBean 列表，用 c:out 输出文本（自动 HTML 转义），
  用 EL 表达式 ${...} 读取 request/session/application 三种作用域中的数据。
  所有表单都带 formToken 隐藏域，后台用它校验请求是否来自本页面。
--%>
<!doctype html>
<html lang="zh-CN">
<head>
<meta charset="UTF-8">
<title>Servlet / JSP / JDBC 课程示例</title>
<style>
body{font-family:system-ui,"Microsoft YaHei",sans-serif;max-width:980px;margin:24px auto;padding:0 16px;line-height:1.6;color:#1f2933}
h1,h2{color:#1f4e3d}
table{width:100%;border-collapse:collapse;margin:12px 0}
th,td{border:1px solid #cbd5e1;padding:8px;text-align:left;vertical-align:top}
th{background:#eef6f1}
form{margin:12px 0;padding:12px;border:1px solid #cbd5e1;border-radius:8px;background:#f8fafc}
form.inline{display:inline;padding:0;border:0;background:none}
label{display:block;margin:8px 0}
input,textarea,select{width:100%;max-width:640px;padding:6px;border:1px solid #94a3b8;border-radius:6px}
button{margin-top:8px;padding:6px 14px;border:0;border-radius:6px;background:#1f6f54;color:#fff;cursor:pointer}
button.danger{background:#b42318}
.ok{color:#166534;background:#dcfce7;padding:8px;border-radius:6px}
.error{color:#991b1b;background:#fee2e2;padding:8px;border-radius:6px}
.hint{color:#475569;font-size:14px}
</style>
</head>
<body>
<h1>Servlet / JSP / JDBC 课程示例</h1>
<p class="hint">本页演示 request、session、application 三种作用域，以及 JSP 动态列表和编辑。数据仅用于课程演示，应用重启后清空。</p>

<c:if test="${not empty message}"><p class="ok"><c:out value="${message}"/></p></c:if>
<c:if test="${not empty errors}">
  <ul class="error">
    <c:forEach var="item" items="${errors}"><li><c:out value="${item}"/></li></c:forEach>
  </ul>
</c:if>
<c:if test="${not empty error}"><p class="error"><c:out value="${error}"/></p></c:if>

<h2>一、Servlet + Session + Cookie</h2>
<%-- 这个表单提交给原生 EchoServlet，而不是 Spring Controller；Servlet 会把 note 写入 session 并设置 Cookie。 --%>
<form action="${pageContext.request.contextPath}/teaching/servlet/echo" method="post">
  <label>演示备注 <input name="note" required maxlength="200" /></label>
  <button type="submit">保存到 session</button>
</form>
<p>session 中的备注：<c:out value="${sessionScope.teachingNote}" default="尚未填写" /></p>
<p>request 作用域消息：<c:out value="${message}" default="无" /></p>
<p>application 作用域共有 <strong><c:out value="${fn:length(applicationScope.teachingNotes)}" default="0" /></strong> 条演示备注。</p>

<h2>二、JSP 动态列表</h2>
<c:choose>
  <c:when test="${empty notes}">
    <p>暂无演示备注。</p>
  </c:when>
  <c:otherwise>
    <table>
      <thead><tr><th>ID</th><th>标题</th><th>作者</th><th>更新时间</th><th>操作</th></tr></thead>
      <tbody>
      <c:forEach var="item" items="${notes}">
        <tr>
          <td><c:out value="${item.id}" /></td>
          <td><c:out value="${item.title}" /></td>
          <td><c:out value="${item.author}" /></td>
          <td><c:out value="${item.updatedAt}" /></td>
          <td>
            <a href="${pageContext.request.contextPath}/teaching/jsp/notes/${item.id}/edit">编辑</a>
            <form class="inline" action="${pageContext.request.contextPath}/teaching/jsp/notes/${item.id}/delete"
                  method="post" onsubmit="return confirm('确认删除这条演示备注？')">
              <input type="hidden" name="formToken" value="${fn:escapeXml(formToken)}" />
              <button type="submit" class="danger">删除</button>
            </form>
          </td>
        </tr>
      </c:forEach>
      </tbody>
    </table>
  </c:otherwise>
</c:choose>

<h2>三、新增演示备注</h2>
<%-- 回填值使用 fn:escapeXml，防止用户输入引号或标签时破坏 HTML 属性。 --%>
<form action="${pageContext.request.contextPath}/teaching/jsp/notes" method="post">
  <input type="hidden" name="formToken" value="${fn:escapeXml(formToken)}" />
  <label>标题 <input name="title" required maxlength="80" value="${fn:escapeXml(formTitle)}" /></label>
  <label>作者 <input name="author" maxlength="40" value="${fn:escapeXml(formAuthor)}" /></label>
  <label>内容 <textarea name="content" required rows="4" maxlength="2000">${fn:escapeXml(formContent)}</textarea></label>
  <button type="submit">创建</button>
</form>

<h2>四、JDBC PreparedStatement 示例</h2>
<p><a href="${pageContext.request.contextPath}/teaching/jdbc">打开 JDBC 物种查询示例</a></p>

<h2>五、AOP 统计（application 作用域）</h2>
<p>教学接口调用 <strong><c:out value="${applicationScope.teachingAuditStats.total}" default="0" /></strong> 次，
失败 <strong><c:out value="${applicationScope.teachingAuditStats.failures}" default="0" /></strong> 次。</p>
<c:if test="${not empty applicationScope.teachingAuditStats.recent}">
  <ul>
    <c:forEach var="line" items="${applicationScope.teachingAuditStats.recent}">
      <li><c:out value="${line}" /></li>
    </c:forEach>
  </ul>
</c:if>
</body>
</html>
