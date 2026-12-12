<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
  <%@ taglib prefix="c" uri="jakarta.tags.core" %>

    <!DOCTYPE html>
    <html lang="zh-CN">

    <head>
      <meta charset="UTF-8">
      <title>个人信息</title>
    </head>

    <body>
      <h1>个人信息</h1>

      <p>账号：
        <c:out value="${user.username}" />
      </p>
      <p>显示名称：
        <c:out value="${user.displayName}" />
      </p>
      <p>邮箱：
        <c:out value="${user.email}" />
      </p>
      <%-- 遍历后端查询出的角色编码，显示对应的中文名称 --%>
        <p>当前角色：</p>

        <ul>
          <c:forEach items="${roleCodes}" var="roleCode">
            <li>
              <c:choose>
                <c:when test="${roleCode == 'REGISTERED_USER'}">
                  普通用户
                </c:when>
                <c:when test="${roleCode == 'EXPERT'}">
                  专家
                </c:when>
                <c:when test="${roleCode == 'FIELD_WORKER'}">
                  作业人员
                </c:when>
                <c:when test="${roleCode == 'ORG_MANAGER'}">
                  单位管理员
                </c:when>
                <c:when test="${roleCode == 'SYSTEM_ADMIN'}">
                  系统管理员
                </c:when>
                <c:when test="${roleCode == 'SUPER_ADMIN'}">
                  超级管理员
                </c:when>
                <c:otherwise>
                  <c:out value="${roleCode}" />
                </c:otherwise>
              </c:choose>
            </li>
          </c:forEach>
        </ul>

        <p><a href="${pageContext.request.contextPath}/account/expert-application">专家认证申请与状态</a></p>
        <form action="${pageContext.request.contextPath}/account/logout" method="post">
          <button type="submit">退出登录</button>
        </form>
    </body>

    </html>