package cn.edu.bjfu.senzhi.modules.knowledge.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import cn.edu.bjfu.senzhi.common.api.ApiException;
import cn.edu.bjfu.senzhi.common.security.SessionIdentity;
import cn.edu.bjfu.senzhi.modules.knowledge.dto.ExpertHandoffRequest;
import cn.edu.bjfu.senzhi.modules.knowledge.dto.ExpertReplyRequest;
import cn.edu.bjfu.senzhi.modules.knowledge.entity.AnswerReference;
import cn.edu.bjfu.senzhi.modules.knowledge.entity.ChatMessage;
import cn.edu.bjfu.senzhi.modules.knowledge.entity.ChatSession;
import cn.edu.bjfu.senzhi.modules.knowledge.entity.ExpertMessage;
import cn.edu.bjfu.senzhi.modules.knowledge.entity.ExpertMessageRow;
import cn.edu.bjfu.senzhi.modules.knowledge.entity.ExpertQuestion;
import cn.edu.bjfu.senzhi.modules.knowledge.entity.ExpertQuestionRow;
import cn.edu.bjfu.senzhi.modules.knowledge.mapper.ExpertQuestionMapper;
import cn.edu.bjfu.senzhi.modules.knowledge.mapper.KnowledgeMapper;
import cn.edu.bjfu.senzhi.modules.knowledge.view.ExpertQuestionView;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** 专家转接的权限、状态和回写规则。 */
class ExpertQuestionServiceTest {
    private KnowledgeMapper db;
    private ExpertQuestionMapper experts;
    private ExpertQuestionService service;
    private final AtomicLong questionIds = new AtomicLong(7);

    @BeforeEach
    void setUp() {
        db = mock(KnowledgeMapper.class);
        experts = mock(ExpertQuestionMapper.class);
        service = new ExpertQuestionService(db, experts, mock(KnowledgeAudit.class));
        doAnswer(invocation -> {
            ExpertQuestion question = invocation.getArgument(0);
            question.setId(questionIds.getAndIncrement());
            return 1;
        }).when(experts).insertQuestion(any());
    }

    @Test
    void ownerCanHandoffAnUnmatchedAssistantMessage() {
        SessionIdentity.Principal owner = principal(1L, "REGISTERED_USER");
        when(db.findChatSessionById(5L)).thenReturn(chatSession(5L, 1L));
        when(db.findChatMessageById(50L)).thenReturn(chatMessage(50L, 5L, "ASSISTANT", "未命中"));
        when(db.findPreviousUserMessage(5L, 50L)).thenReturn(chatMessage(49L, 5L, "USER", "外星生物是什么"));
        when(experts.findQuestionBySourceMessage(50L)).thenReturn(null);
        when(experts.findQuestionRowById(7L)).thenReturn(questionRow(7L, "外星生物是什么", "UNASSIGNED", 50L));
        when(experts.findMessages(7L)).thenReturn(List.of());

        ExpertQuestionView result = service.createHandoff(owner, 5L, new ExpertHandoffRequest(50L));

        assertEquals("7", result.id());
        assertEquals("外星生物是什么", result.title());
        assertEquals("UNASSIGNED", result.status());
        verify(experts).insertQuestion(any());
    }

    @Test
    void userCannotHandoffAnotherUsersSession() {
        SessionIdentity.Principal other = principal(2L, "REGISTERED_USER");
        when(db.findChatSessionById(5L)).thenReturn(chatSession(5L, 1L));

        ApiException error = assertThrows(ApiException.class,
            () -> service.createHandoff(other, 5L, new ExpertHandoffRequest(50L)));
        assertEquals(403, error.status);
        verify(experts, never()).insertQuestion(any());
    }

    @Test
    void reviewerReplyWritesBackToChatAndMarksAnswered() {
        SessionIdentity.Principal expert = principal(9L, "EXPERT");
        when(experts.lockQuestionById(7L)).thenReturn(question(7L, 3L, "PROCESSING", 50L));
        when(experts.findExpertProfileId(9L)).thenReturn(3L);
        when(experts.findQuestionRowById(7L)).thenReturn(questionRow(7L, "问题", "ANSWERED", 50L));
        when(experts.findMessages(7L)).thenReturn(List.of(messageRow(11L, "答复内容")));
        when(db.findChatMessageById(50L)).thenReturn(chatMessage(50L, 5L, "ASSISTANT", "未命中"));
        when(db.findChatSessionById(5L)).thenReturn(chatSession(5L, 1L));

        ExpertQuestionView result = service.reply(expert, 7L, new ExpertReplyRequest("答复内容"));

        assertEquals("ANSWERED", result.status());
        assertEquals(1, result.messages().size());
        verify(experts).insertMessage(any(ExpertMessage.class));
        verify(experts).updateQuestionStatus(7L, "ANSWERED");
        verify(db).insertChatMessage(argThat(message ->
            "EXPERT".equals(message.getAnswerMode()) && message.getContent().startsWith("专家答复：")));
    }

    @Test
    void otherExpertCannotReplyToAssignedQuestion() {
        SessionIdentity.Principal expert = principal(9L, "EXPERT");
        when(experts.lockQuestionById(7L)).thenReturn(question(7L, 3L, "PROCESSING", 50L));
        when(experts.findExpertProfileId(9L)).thenReturn(4L);

        ApiException error = assertThrows(ApiException.class,
            () -> service.reply(expert, 7L, new ExpertReplyRequest("答复")));
        assertEquals(403, error.status);
        verify(experts, never()).insertMessage(any());
    }

    @Test
    void normalUserCannotAcceptQuestion() {
        SessionIdentity.Principal user = principal(1L, "REGISTERED_USER");
        ApiException error = assertThrows(ApiException.class, () -> service.accept(user, 7L));
        assertEquals(403, error.status);
        verify(experts, never()).assignQuestion(anyLong(), any(), any());
    }

    @Test
    void answeredQuestionCannotBeRepliedAgain() {
        SessionIdentity.Principal expert = principal(9L, "EXPERT");
        when(experts.lockQuestionById(7L)).thenReturn(question(7L, 3L, "ANSWERED", 50L));

        ApiException error = assertThrows(ApiException.class,
            () -> service.reply(expert, 7L, new ExpertReplyRequest("再答一次")));
        assertEquals(409, error.status);
        verify(experts, never()).insertMessage(any());
    }

    @Test
    void expertWithoutActiveProfileCannotAccept() {
        SessionIdentity.Principal expert = principal(9L, "EXPERT");
        when(experts.lockQuestionById(7L)).thenReturn(question(7L, null, "UNASSIGNED", 50L));
        when(experts.findExpertProfileId(9L)).thenReturn(null);

        ApiException error = assertThrows(ApiException.class, () -> service.accept(expert, 7L));
        assertEquals(403, error.status);
        verify(experts, never()).assignQuestion(anyLong(), any(), any());
    }

    @Test
    void adminWithoutProfileCanReplyDirectlyWithoutClaimingAssignment() {
        SessionIdentity.Principal admin = principal(10L, "SUPER_ADMIN");
        when(experts.lockQuestionById(7L)).thenReturn(question(7L, null, "UNASSIGNED", 50L));
        when(experts.findExpertProfileId(10L)).thenReturn(null);
        when(experts.findQuestionRowById(7L)).thenReturn(questionRow(7L, "问题", "ANSWERED", 50L));
        when(experts.findMessages(7L)).thenReturn(List.of(messageRow(11L, "管理员答复")));
        when(db.findChatMessageById(50L)).thenReturn(chatMessage(50L, 5L, "ASSISTANT", "未命中"));
        when(db.findChatSessionById(5L)).thenReturn(chatSession(5L, 1L));

        ExpertQuestionView result = service.reply(admin, 7L, new ExpertReplyRequest("管理员答复"));

        assertEquals("ANSWERED", result.status());
        verify(experts, never()).assignQuestion(anyLong(), any(), any());
        verify(experts).updateQuestionStatus(7L, "ANSWERED");
    }

    @Test
    void lostAcceptRaceReturnsConflict() {
        SessionIdentity.Principal expert = principal(9L, "EXPERT");
        when(experts.lockQuestionById(7L)).thenReturn(question(7L, null, "UNASSIGNED", 50L));
        when(experts.findExpertProfileId(9L)).thenReturn(3L);
        when(experts.assignQuestion(7L, 3L, "PROCESSING")).thenReturn(0);

        ApiException error = assertThrows(ApiException.class, () -> service.accept(expert, 7L));
        assertEquals(409, error.status);
    }

    @Test
    void matchedOrExpertAnswerCannotBeHandedOff() {
        SessionIdentity.Principal owner = principal(1L, "REGISTERED_USER");
        when(db.findChatSessionById(5L)).thenReturn(chatSession(5L, 1L));
        ChatMessage expertAnswer = chatMessage(50L, 5L, "ASSISTANT", "专家答复：已有答案");
        expertAnswer.setAnswerMode("EXPERT");
        when(db.findChatMessageById(50L)).thenReturn(expertAnswer);

        ApiException error = assertThrows(ApiException.class,
            () -> service.createHandoff(owner, 5L, new ExpertHandoffRequest(50L)));
        assertEquals(400, error.status);

        ChatMessage template = chatMessage(51L, 5L, "ASSISTANT", "找到 1 个相关条目");
        when(db.findChatMessageById(51L)).thenReturn(template);
        when(db.findReferencesByMessages(List.of(51L))).thenReturn(
            List.of(new AnswerReference()));
        ApiException matched = assertThrows(ApiException.class,
            () -> service.createHandoff(owner, 5L, new ExpertHandoffRequest(51L)));
        assertEquals(400, matched.status);
    }

    private static SessionIdentity.Principal principal(long id, String role) {
        return new SessionIdentity.Principal(id, "测试用户", List.of(role));
    }

    private static ChatSession chatSession(long id, long userId) {
        ChatSession session = new ChatSession();
        session.setId(id);
        session.setUserId(userId);
        session.setTitle("测试会话");
        return session;
    }

    private static ChatMessage chatMessage(long id, long sessionId, String type, String content) {
        ChatMessage message = new ChatMessage();
        message.setId(id);
        message.setSessionId(sessionId);
        message.setMessageType(type);
        message.setContent(content);
        if ("ASSISTANT".equals(type)) message.setAnswerMode("TEMPLATE");
        return message;
    }

    private static ExpertQuestion question(long id, Long assignedExpertId, String status, Long sourceMessageId) {
        ExpertQuestion question = new ExpertQuestion();
        question.setId(id);
        question.setAskerId(1L);
        question.setTitle("问题");
        question.setBackground("背景");
        question.setAssignedExpertId(assignedExpertId);
        question.setStatus(status);
        question.setSourceMessageId(sourceMessageId);
        return question;
    }

    private static ExpertQuestionRow questionRow(long id, String title, String status, Long sourceMessageId) {
        ExpertQuestionRow row = new ExpertQuestionRow();
        row.setId(id);
        row.setTitle(title);
        row.setBackground("背景");
        row.setStatus(status);
        row.setAskerId(1L);
        row.setAskerName("提问人");
        row.setSourceMessageId(sourceMessageId);
        row.setCreatedAt(LocalDateTime.now());
        return row;
    }

    private static ExpertMessageRow messageRow(long id, String content) {
        ExpertMessageRow row = new ExpertMessageRow();
        row.setId(id);
        row.setContent(content);
        row.setMessageType("REPLY");
        row.setAuthorName("专家");
        row.setCreatedAt(LocalDateTime.now());
        return row;
    }
}
