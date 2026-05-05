package com.yupi.yuaiagent.app;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.ArrayList;
import java.util.List;

@SpringBootTest
public class LoveAppTest2 {

    @Autowired
    private ChatModel chatModel;
    LoveApp loveApp;


    @Test
    void testChat(){
        List<Message> messages = new ArrayList<>();
        // 第一轮
        messages.add(new SystemMessage("你是一个恋爱小助手, 帮助用户进行恋爱"));
        messages.add(new UserMessage("我想找个兴趣爱好相同的另一半"));
        ChatResponse res = chatModel.call(new Prompt(messages));
        String content = res.getResult().getOutput().getText();

        messages.add(new AssistantMessage(content));
        // 第二轮
        messages.add(new UserMessage("我叫什么来着? 刚跟你说过, 帮我回忆一下"));
        res = chatModel.call(new Prompt(messages));
        content = res.getResult().getOutput().getText();

        messages.add(new AssistantMessage(content));
        // 第三轮
        messages.add(new UserMessage("我叫什么来着? 刚跟你说过, 帮我回忆一下"));
        res = chatModel.call(new Prompt(messages));
        content = res.getResult().getOutput().getText();

        System.out.printf("content: %s\n", content);
    }
}
