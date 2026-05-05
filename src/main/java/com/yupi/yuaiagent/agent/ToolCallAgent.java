package com.yupi.yuaiagent.agent;

import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.model.tool.ToolCallingChatOptions;
import org.springframework.ai.model.tool.ToolCallingManager;
import org.springframework.ai.model.tool.ToolExecutionResult;
import org.springframework.ai.tool.ToolCallback;

/**
 * 处理工具调用的基础代理类, 具体实现了 think 和 act 方法, 可以用作创建实例的父类
 */
@EqualsAndHashCode(callSuper = true)
@Data
@Slf4j
public class ToolCallAgent extends ReActAgent {
    // 可用的工具
    private ToolCallback[] availableTools;
    // 保存工具调用信息的响应结果 (要调用哪些工具)
    private ChatResponse toolCallChatResponse;

    // 工具调用管理者
    private ToolCallingManager toolCallingManager;

    // 禁用 Spring AI 内置的工具调用机制, 自己维护选项和消息上下文
    private ChatOptions chatOptions;

    public ToolCallAgent(ToolCallback[] availableTools) {
        super();
        this.availableTools = availableTools;
        this.toolCallingManager = ToolCallingManager.builder().build();
        // 注意：DashScope 模型对 internalToolExecutionEnabled(false) 支持不完善
        // 这里仅配置工具回调，实际的工具执行控制通过 think/act 方法手动实现
        this.chatOptions = ToolCallingChatOptions.builder()
                .toolCallbacks(availableTools)
                // .internalToolExecutionEnabled(false)  // DashScope 可能不支持此配置
                .build();
    }

    @Override
    public boolean think() {
        // 1. 构建 Prompt，使用自定义的 chatOptions（禁用了自动工具执行）
        Prompt prompt = new Prompt(getMessageList(), chatOptions);
        
        // 2. 调用大模型，获取响应
        toolCallChatResponse = getChatClient().prompt(prompt).call().chatResponse();
        
        // 3. 检查是否有工具调用请求
        boolean hasToolCalls = toolCallChatResponse.hasToolCalls();
        
        if (hasToolCalls) {
            log.info("模型决定调用工具");
        } else {
            log.info("模型无需调用工具");
        }
        
        return hasToolCalls;
    }

    @Override
    public String act() {
        if (toolCallChatResponse == null || !toolCallChatResponse.hasToolCalls()) {
            return "没有工具需要执行";
        }
        
        try {
            // 1. 使用 ToolCallingManager 手动执行工具调用
            ToolExecutionResult toolExecutionResult = toolCallingManager.executeToolCalls(
                new Prompt(getMessageList(), chatOptions), 
                toolCallChatResponse
            );
            
            // 2. 将工具执行结果添加到消息历史中
            getMessageList().addAll(toolExecutionResult.conversationHistory());
            
            // 3. 再次调用大模型，让模型基于工具结果生成最终回答
            ChatResponse finalResponse = getChatClient()
                .prompt(new Prompt(getMessageList(), chatOptions))
                .call()
                .chatResponse();
            
            String result = finalResponse.getResult().getOutput().getText();
            log.info("工具执行完成，最终结果: {}", result);
            
            return result;
        } catch (Exception e) {
            log.error("工具执行失败", e);
            return "工具执行失败: " + e.getMessage();
        }
    }
}
