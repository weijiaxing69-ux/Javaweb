<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<%--
  JDBC 查询结果页。rows 是 TeachingJdbcController 传入的 TeachingSpecies 列表，
  JSP 用 c:forEach 遍历 JavaBean，再通过 getter 读取每一列。
--%>
<!doctype html>
<html lang="zh-CN">
<head>
<meta charset="UTF-8">
<title>JDBC 物种查询示例</title>
<style>
body{font-family:system-ui,"Microsoft YaHei",sans-serif;max-width:980px;margin:24px auto;padding:0 16px;line-height:1.6;color:#1f2933}
h1,h2{color:#1f4e3d}
table{width:100%;border-collapse:collapse;margin:12px 0}
th,td{border:1px solid #cbd5e1;padding:8px;text-align:left}
th{background:#eef6f1}
form{margin:12px 0;padding:12px;border:1px solid #cbd5e1;border-radius:8px;background:#f8fafc}
input{padding:8px;border:1px solid #94a3b8;border-radius:6px;min-width:280px}
button{padding:8px 16px;border:0;border-radius:6px;background:#1f6f54;color:#fff;cursor:pointer}
.error{color:#991b1b;background:#fee2e2;padding:8px;border-radius:6px}
.hint{color:#475569;font-size:14px}
code{background:#f1f5f9;padding:2px 4px;border-radius:4px}
</style>
</head>
<body>
<h1>JDBC 物种查询示例</h1>
<p class="hint">这里不使用 MyBatis，而是直接使用 <code>DataSource</code>、<code>Connection</code>、<code>PreparedStatement</code>、<code>ResultSet</code> 和 try-with-resources。</p>

<form action="${pageContext.request.contextPath}/teaching/jdbc" method="get">
  <label>中文名或学名关键词
    <input name="keyword" maxlength="60" value="${fn:escapeXml(keyword)}" placeholder="例如：大熊猫" />
  </label>
  <button type="submit">查询</button>
  <a href="${pageContext.request.contextPath}/teaching/jsp">返回 JSP 示例</a>
</form>

<c:if test="${not empty error}"><p class="error"><c:out value="${error}" /></p></c:if>
<c:if test="${not empty elapsedMs}">
  <p class="hint">查询耗时：<c:out value="${elapsedMs}" /> ms；最多返回 <c:out value="${maxRows}" /> 条已审核物种。</p>
</c:if>

<c:choose>
  <c:when test="${empty rows and empty error}">
    <p>没有查询到符合条件的物种。</p>
  </c:when>
  <c:otherwise>
    <table>
      <thead><tr><th>ID</th><th>中文名</th><th>学名</th><th>类别</th><th>分类节点</th></tr></thead>
      <tbody>
      <c:forEach var="row" items="${rows}">
        <tr>
          <td><c:out value="${row.id}" /></td>
          <td><c:out value="${row.nameZh}" /></td>
          <td><em><c:out value="${row.scientificName}" /></em></td>
          <td>
            <c:choose>
              <c:when test="${row.category eq 'ANIMAL'}">动物</c:when>
              <c:when test="${row.category eq 'PLANT'}">植物</c:when>
              <c:otherwise><c:out value="${row.category}" /></c:otherwise>
            </c:choose>
          </td>
          <td><c:out value="${row.taxonName}" /></td>
        </tr>
      </c:forEach>
      </tbody>
    </table>
  </c:otherwise>
</c:choose>

<h2>这个示例体现的 JDBC 步骤</h2>
<ol>
  <li>从 Spring 容器取得 <code>DataSource</code>，调用 <code>getConnection()</code> 获取连接。</li>
  <li>用 <code>PreparedStatement</code> 执行带 <code>?</code> 占位符的 SQL，所有值通过 <code>setString</code>/<code>setInt</code> 绑定。</li>
  <li>用 <code>ResultSet</code> 逐行读取，封装为 JavaBean。</li>
  <li>三个资源都用 try-with-resources 自动关闭，避免连接泄漏。</li>
  <li>查询条件只允许已审核、未删除的物种，与业务模块的可见性规则保持一致。</li>
</ol>
</body>
</html>
