package cn.edu.bjfu.senzhi.modules.knowledge.mapper;

import cn.edu.bjfu.senzhi.modules.knowledge.entity.ExpertMessage;
import cn.edu.bjfu.senzhi.modules.knowledge.entity.ExpertMessageRow;
import cn.edu.bjfu.senzhi.modules.knowledge.entity.ExpertQuestion;
import cn.edu.bjfu.senzhi.modules.knowledge.entity.ExpertQuestionRow;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 专家问题 MyBatis Mapper。
 *
 * <p>使用平台共享的 expert_question / expert_message 表；知识模块只负责
 * “从问答转专家”和专家答复，完整的资格审核、分派队列由成员4社区模块维护。</p>
 */
@Mapper
public interface ExpertQuestionMapper {
    ExpertQuestion findQuestionById(@Param("id") long id);
    ExpertQuestion lockQuestionById(@Param("id") long id);
    ExpertQuestion findQuestionBySourceMessage(@Param("messageId") long messageId);
    ExpertQuestionRow findQuestionRowById(@Param("id") long id);
    List<ExpertQuestionRow> findQuestions(@Param("status") String status,@Param("expertId") Long expertId,
        @Param("limit") int limit,@Param("offset") int offset);
    long countQuestions(@Param("status") String status,@Param("expertId") Long expertId);
    Long findExpertProfileId(@Param("userId") long userId);
    int insertQuestion(@Param("question") ExpertQuestion question);
    int assignQuestion(@Param("id") long id,@Param("expertId") Long expertId,
        @Param("status") String status);
    int updateQuestionStatus(@Param("id") long id,@Param("status") String status);
    int insertMessage(@Param("message") ExpertMessage message);
    List<ExpertMessageRow> findMessages(@Param("questionId") long questionId);
}
