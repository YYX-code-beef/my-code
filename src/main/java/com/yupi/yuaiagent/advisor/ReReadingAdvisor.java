package com.yupi.yuaiagent.advisor;

import org.springframework.ai.chat.client.ChatClientRequest;
import org.springframework.ai.chat.client.ChatClientResponse;
import org.springframework.ai.chat.client.advisor.api.CallAdvisor;
import org.springframework.ai.chat.client.advisor.api.CallAdvisorChain;
import org.springframework.ai.chat.client.advisor.api.StreamAdvisor;
import org.springframework.ai.chat.client.advisor.api.StreamAdvisorChain;
import reactor.core.publisher.Flux;

/**
 * 自定义 Re2 Advisor
 * 可提高大型语言模型的推理能力
 */
public class ReReadingAdvisor implements CallAdvisor, StreamAdvisor {


	/**
	 * 执行请求前, 改写 Prompt
	 * @param request
	 * @return
	 */
	private ChatClientRequest before(ChatClientRequest request) {
		String userText = request.prompt().getUserMessage().getText();
		String newUserText = """
				%s
				Read the question again: %s
				""".formatted(userText, userText);
		
		var newPrompt = request.prompt().augmentUserMessage(newUserText);
		return ChatClientRequest.builder()
				.prompt(newPrompt)
				.build();
	}

	@Override
	public ChatClientResponse adviseCall(ChatClientRequest request, CallAdvisorChain chain) {
		return chain.nextCall(this.before(request));
	}

	@Override
	public Flux<ChatClientResponse> adviseStream(ChatClientRequest request, StreamAdvisorChain chain) {
		return chain.nextStream(this.before(request));
	}

	@Override
	public int getOrder() {
		return 0;
	}

	@Override
	public String getName() {
		return this.getClass().getSimpleName();
	}
}
