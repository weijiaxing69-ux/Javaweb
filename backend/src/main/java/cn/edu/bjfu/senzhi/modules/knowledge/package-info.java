/**
 * 物种图鉴与知识服务。负责人：成员2。范围：分类树、物种、收藏、知识关系、科普、知道问答与引用。
 *
 * <p>分层：controller 接收强类型 DTO；service 处理权限、事务和业务规则；
 * mapper 通过 XML 操作实体；view 负责前端响应字段。业务数据不再使用
 * Map&lt;String,Object&gt; 传递。</p>
 */
package cn.edu.bjfu.senzhi.modules.knowledge;
