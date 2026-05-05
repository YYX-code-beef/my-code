package com.yupi.yuaiagent.chatmemory;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

public class FileBasedChatMemory implements ChatMemory {

    private final String BASE_DIR;
    private final ObjectMapper objectMapper;

    //构造对象时, 指定文件保存目录
    public FileBasedChatMemory(String dir) {
        this.BASE_DIR = dir;
        //创建目录
        File baseDir = new File(dir);
        if (!baseDir.exists()) {
            baseDir.mkdirs();
        }
        
        // 初始化 ObjectMapper
        this.objectMapper = new ObjectMapper();
    }

    //添加消息
    @Override
    public void add(String conversationId, Message message) {
        List<Message> messageList = getOrCreateConversation(conversationId);
        messageList.add(message);
        saveConversation(conversationId, messageList);
    }

    //添加消息列表
    @Override
    public void add(String conversationId, List<Message> messages) {
        List<Message> messageList = getOrCreateConversation(conversationId);
        messageList.addAll(messages);
        saveConversation(conversationId, messageList);
    }

    //查询
    @Override
    public List<Message> get(String conversationId) {
        List<Message> messageList = getOrCreateConversation(conversationId);
        return messageList.stream()
                .skip(Math.max(0, messageList.size() - 10))
                .toList();
    }

    //清空
    @Override
    public void clear(String conversationId) {
        File file = getConversationFile(conversationId);
        if (file.exists()) {
            file.delete();
        }
    }

    /**
     * 获取或创建会话消息的列表
     */
    private List<Message> getOrCreateConversation(String conversationId) {
        File file = getConversationFile(conversationId);
        if (!file.exists()) {
            return new ArrayList<>();
        }
        try {
            String content = Files.readString(file.toPath());
            if (content.isEmpty()) {
                return new ArrayList<>();
            }
            // 自定义反序列化逻辑
            return deserializeMessages(content);
        } catch (Exception e) {
            System.err.println("读取会话文件失败，将重置该会话: " + e.getMessage());
            e.printStackTrace();
            file.delete();
            return new ArrayList<>();
        }
    }

    /**
     * 反序列化消息列表
     */
    private List<Message> deserializeMessages(String json) throws IOException {
        List<Message> messages = new ArrayList<>();
        JsonNode rootNode = objectMapper.readTree(json);
        
        for (JsonNode node : rootNode) {
            String messageType = node.get("messageType").asText();
            String text = node.has("text") ? node.get("text").asText() : "";
            
            switch (messageType) {
                case "USER" -> messages.add(new UserMessage(text));
                case "ASSISTANT" -> messages.add(new AssistantMessage(text));
                case "SYSTEM" -> messages.add(new SystemMessage(text));
                default -> System.err.println("未知的消息类型: " + messageType);
            }
        }
        
        return messages;
    }

    /**
     * 保存会话消息列表
     */
    private void saveConversation(String conversationId, List<Message> messages) {
        File file = getConversationFile(conversationId);
        try {
            String json = objectMapper.writeValueAsString(messages);
            Files.writeString(file.toPath(), json);
        } catch (IOException e) {
            System.err.println("保存会话文件失败: " + e.getMessage());
        }
    }
    
    /**
     * 每个会话文件单独保存
     * @param conversationId
     * @return
     */
    private File getConversationFile(String conversationId) {
        return new File(BASE_DIR, conversationId + ".json");
    }
}
