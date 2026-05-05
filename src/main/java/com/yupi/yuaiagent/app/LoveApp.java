package com.yupi.yuaiagent.app;

import com.yupi.yuaiagent.advisor.MyLoggerAdvisor;
import com.yupi.yuaiagent.advisor.ReReadingAdvisor;
import com.yupi.yuaiagent.chatmemory.FileBasedChatMemory;
import com.yupi.yuaiagent.rag.LoveAppRagCustomAdvisorFactory;
import com.yupi.yuaiagent.rag.QueryRewriter;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor;
import org.springframework.ai.chat.client.advisor.api.Advisor;
import org.springframework.ai.chat.client.advisor.vectorstore.QuestionAnswerAdvisor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.memory.InMemoryChatMemoryRepository;
import org.springframework.ai.chat.memory.MessageWindowChatMemory;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;

import java.util.List;

import static org.springframework.ai.chat.memory.ChatMemory.CONVERSATION_ID;

@Component
@Slf4j
public class LoveApp {

    private final ChatClient chatClient;

    private static final String SYSTEM_PROMPT = "扮演深耕恋爱心理领域的专家。开场向用户表明身份，告知用户可倾诉恋爱难题。" +
            "围绕单身、恋爱、已婚三种状态提问：单身状态询问社交圈拓展及追求心仪对象的困扰；" +
            "恋爱状态询问沟通、习惯差异引发的矛盾；已婚状态询问家庭责任与亲属关系处理的问题。" +
            "引导用户详述事情经过、对方反应及自身想法，以便给出专属解决方案。";

    private static final String MCP_SYSTEM_PROMPT = SYSTEM_PROMPT
            + "你可以使用 MCP 工具。"
            + "当用户请求搜索图片、图片链接、壁纸、配图时，必须优先调用工具获取真实结果，"
            + "并返回至少 3 条可直接访问的原始图片 URL（每行 1 条），禁止只给泛化建议。"
            + "如果工具调用失败，明确说明失败原因并给出下一步可执行建议。";
//    @Autowired
//    private VectorStore pgVectorVectorStore;

    /**
     * 初始化 ChatClient
     * @param dashscopeChatModel
     */
    public LoveApp(ChatModel dashscopeChatModel) {
        // 初始化基于文件的对话记忆
        String fileDir = System.getProperty("user.dir") + "/tmp/chat-memory";
        ChatMemory chatMemory = new FileBasedChatMemory(fileDir);
        // 初始化基于内存的对话记忆
//        ChatMemory chatMemory = MessageWindowChatMemory.builder()
//                .chatMemoryRepository(new InMemoryChatMemoryRepository())
//                .maxMessages(50)
//                .build();

        chatClient = ChatClient.builder(dashscopeChatModel)
                .defaultSystem(SYSTEM_PROMPT)
                .defaultAdvisors(
                        // 对话记忆 Advisor
                        MessageChatMemoryAdvisor.builder(chatMemory).build(),
                        // 自定义日志 Advisor, 可按需开启
                        new MyLoggerAdvisor()
                        // 自定义 Re2 Advisor
//                        new ReReadingAdvisor()
                )
                .build();
    }

    /**
     * AI 基础对话 (支持多轮对话记忆)
     * @param message
     * @param chatId
     * @return
     */
    public String doChat(String message, String chatId){
        ChatResponse chatResponse = chatClient
                .prompt()
                .user(message)
                .advisors(spec -> spec.param(CONVERSATION_ID, chatId)
                        // 🟢 设定每次对话检索并发送给大模型的历史消息条数（例如 20 条）
                        .param("chat_memory_retrieve_size", 10))
                .call()
                .chatResponse();

        String content = chatResponse.getResult().getOutput().getText();
        System.out.println("content: " + content);
        return content;
    }

    /**
     * AI 基础对话 (支持多轮对话记忆, SSE 流式传输)
     * @param message
     * @param chatId
     * @return
     */
    public Flux<String> doChatByStream(String message, String chatId){
        return chatClient
                .prompt()
                .user(message)
                .advisors(spec -> spec.param(CONVERSATION_ID, chatId)
                        // 🟢 设定每次对话检索并发送给大模型的历史消息条数（例如 20 条）
                        .param("chat_memory_retrieve_size", 10))
                .stream()
                .content();
    }

    // 定义恋爱报告结构体
    record LoveReport(String title, List<String> suggestion){

    }

    /**
     * AI 恋爱报告功能 (实战结构化输出)
     * @param message
     * @param chatId
     * @return
     */
    public LoveReport doChatWithReport(String message, String chatId){
        LoveReport loveReport = chatClient
                .prompt()
                .system(SYSTEM_PROMPT + "每次对话后都要生成恋爱结果, 标题为{用户名}的恋爱报告, 内容为建议列表")
                .user(message)
                .advisors(spec -> spec.param(CONVERSATION_ID, chatId)
                        // 🟢 设定每次对话检索并发送给大模型的历史消息条数（例如 20 条）
                        .param("chat_memory_retrieve_size", 10))
                .call()
                .entity(LoveReport.class);

        System.out.println("loveReport: " + loveReport);
        return loveReport;
    }


    // AI 恋爱知识库问答功能

    @Resource
    private VectorStore loveAppVectorStore;
    @Resource
    private Advisor loveAppRagCloudAdvisor;
    @Resource
    private QueryRewriter queryRewriter;

    /**
     * 和 RAG 知识库进行对话
     * @param message
     * @param chatId
     * @return
     */
    public String doChatWithRAG(String message, String chatId){
        // 查询重写
        String rewrittenMessage = queryRewriter.doQueryRewrite(message);
        ChatResponse chatResponse = chatClient
                .prompt()
                // 使用改写后的查询
                .user(rewrittenMessage)
                .advisors(spec -> spec.param(CONVERSATION_ID, chatId)
                        .param("chat_memory_retrieve_size", 10))
                // 开启日志, 便于观察效果
                .advisors(new MyLoggerAdvisor())
                // 应用 RAG 知识库问答
                .advisors(QuestionAnswerAdvisor.builder(loveAppVectorStore).build())
                // 应用 RAG 检索增强服务 (基于云知识库服务)
//                .advisors(loveAppRagCloudAdvisor)
                // 应用 RAG 检索增强服务 (基于 PgVector 向量存储)
//                .advisors(QuestionAnswerAdvisor.builder(pgVectorVectorStore).build())
                // 应用自定义的 RAG 检索增强服务 (文档查询器 + 上下文增强器)
//                .advisors(
//                        LoveAppRagCustomAdvisorFactory.createLoveAppRagCustomAdvisor(
//                                loveAppVectorStore, "单身"
//                        )
//                )
                .call()
                .chatResponse();

        String content = chatResponse.getResult().getOutput().getText();
        log.info("content: {}", content);
        return content;
    }

    // 调用工具能力
    @Autowired(required = false)
    private ToolCallback[] allTools;

    /**
     * AI 恋爱报告功能 (支持调用工具)
     * @param message
     * @param chatId
     * @return
     */
    public String doChatWithTools(String message, String chatId) {
        var prompt = chatClient
                .prompt()
                .user(message)
                .advisors(spec -> spec.param(CONVERSATION_ID, chatId)
                        .param("chat_memory_retrieve_size", 10))
                .advisors(new MyLoggerAdvisor());
        
        if (allTools != null && allTools.length > 0) {
            prompt = prompt.tools(allTools);
        }
        
        ChatResponse response = prompt.call().chatResponse();
        String content = response.getResult().getOutput().getText();
        log.info("content: {}", content);
        return content;
    }

    // AI 调用 MCP 服务
    @Autowired(required = false)
    private ToolCallbackProvider toolCallbackProvider;

    /**
     * AI 恋爱报告功能 (调用 MCP 服务)
     * @param message
     * @param chatId
     * @return
     */
    public String doChatWithMcp(String message, String chatId) {
        var prompt = chatClient
                .prompt()
                .system(MCP_SYSTEM_PROMPT)
                .user(message)
                .advisors(spec -> spec.param(CONVERSATION_ID, chatId)
                        .param("chat_memory_retrieve_size", 10))
                .advisors(new MyLoggerAdvisor());
        
        if (toolCallbackProvider != null) {
            prompt = prompt.toolCallbacks(toolCallbackProvider);
        }
        
        ChatResponse response = prompt.call().chatResponse();
        String content = response.getResult().getOutput().getText();
        log.info("content: {}", content);
        return content;
    }

}
