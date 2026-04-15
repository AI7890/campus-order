package com.xiaozhi.ai;

import java.util.ArrayList;
import java.util.List;
import lombok.Data;

@Data
public class AiChatRequest {

    private String sessionId;
    private String requestId;
    private String message;
    private List<Turn> history = new ArrayList<>();

    @Data
    public static class Turn {

        private String role;
        private String content;
    }
}
