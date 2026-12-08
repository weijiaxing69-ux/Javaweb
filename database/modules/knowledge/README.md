# 物种图鉴与知识服务

负责人：成员2。范围：分类树、物种、收藏、知识关系、科普、知道问答与引用。

提交表/字段/状态/关联及迁移设计，先共同审核公共实体，不独立复制其他模块的表。

## 知识模块使用的 9 张表

下表是知识模块自己维护的 9 张表；另外还会写入平台共享的 `expert_question` / `expert_message`（见“问答转专家”），这两张表的所有权属于专家/社区模块，知识模块不复制、不改表结构。

| 表 | 作用 | 关键约束 |
| --- | --- | --- |
| `taxon` | 界门纲目科属种分类树 | `parent_id` 自关联；删除前检查下级分类和物种 |
| `species` | 物种档案 | 学名唯一；必须挂“种”级分类；`review_status` 控制公开 |
| `article` | 科普文章 | 状态机 DRAFT/PENDING/PUBLISHED/RETURNED/OFFLINE |
| `knowledge_entity` | 图谱节点 | SPECIES/OBSERVATION/ARTICLE 必须且只能绑定对应对象 |
| `knowledge_relation` | 图谱边 | `(subject_id,predicate,object_id)` 唯一；主体不能等于客体 |
| `favorite` | 物种收藏 | `(user_id,species_id)` 唯一；取消收藏置 `is_active=0` |
| `chat_session` | 知道问答会话 | 按用户隔离；逻辑删除 |
| `chat_message` | 会话消息 | USER/ASSISTANT 两类；按会话和时间排序 |
| `answer_reference` | 回答引用 | 关联助手消息与真实知识节点，`(message_id,entity_id)` 唯一 |

## 关系链

```text
taxon 1 ── n species 1 ── 1 knowledge_entity
article 1 ── 1 knowledge_entity
knowledge_entity n ── n knowledge_entity（通过 knowledge_relation 三元组）
user 1 ── n favorite n ── 1 species
user 1 ── n chat_session 1 ── n chat_message 1 ── n answer_reference n ── 1 knowledge_entity
```

物种详情的样本计数来自只读视图 `v_species_sample_counts`，不在 `species` 表中冗余存储。

## 物种外部名称映射约定

识别、样本等模块接入物种时，统一按下面的规则解析，不能把中文名直接当外键：

1. 平台唯一外键是 `species.id`；外部系统保存该 ID，不保存中文名或外部名称作为关联键。
2. 调用 `GET /api/knowledge/species/resolve?scientificName=...&nameZh=...`：
   - 先按 `scientificName` 精确匹配（不区分大小写）；
   - 学名未命中时再按 `nameZh` 精确匹配；
   - 不做模糊匹配，避免把识别结果误关联到近似物种。
3. 返回 `matched=true` 时使用 `speciesId`；`matchType` 说明命中学名还是中文名。
4. 返回 `matched=false` 且 `matchType=AMBIGUOUS` 时，从 `candidates` 中人工选择，不要自动取第一条。
5. 返回 `matchType=NOT_FOUND` 时，先补物种档案或确认外部名称，不能自动创建物种。
6. 只返回已审核物种；待审核/退回物种不参与识别映射。
7. GBIF、IUCN、iNaturalist 等外部系统的自有 ID 由调用方保存；如确需平台保存，另建 `(source_system, external_id, species_id)` 映射，不把外部 ID 写进 `species` 表。

## 问答转专家

知道问答未命中时，用户可在会话中把该轮助手回答转成专家问题：

- `POST /api/knowledge/chat-sessions/{sessionId}/expert-questions`，请求 `{ "messageId": "..." }`；
- 排除 `answer_mode=EXPERT` 的专家答复，且回答没有任何 `answer_reference` 引用时才能转专家；同一回答重复提交返回已有工单，同一用户 1 秒内最多提交一次；
- 写入平台共享的 `expert_question` / `expert_message` 表，状态从 `UNASSIGNED` 开始；`expert_question.source_message_id` 有唯一索引，防止并发重复建单；
- 专家/管理员通过 `GET /api/knowledge/expert-questions` 查看，`POST .../{id}/accept` 受理，`POST .../{id}/reply` 答复；
- 受理要求专家档案为 `ACTIVE` 且未删除；受理后其他专家不能抢单；
- 只有 `PROCESSING` / `WAITING_SUPPLEMENT` 状态可答复，`ANSWERED` / `CLOSED` 状态拒绝重复答复；
- 答复会以 `answer_mode=EXPERT` 追加回原问答会话，提问人刷新会话即可看到。

